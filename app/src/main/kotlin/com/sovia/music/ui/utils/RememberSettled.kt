package com.sovia.music.ui.utils

import androidx.compose.runtime.*
import kotlinx.coroutines.delay

@Composable
fun <T:Any> rememberSettled(value:T,delayMs:Long):T? {
    var committed by remember{mutableStateOf<T?>(value)}
    LaunchedEffect(value,delayMs) {
        if(committed!=value) {
            committed=null
            if(delayMs>0) delay(delayMs)
            committed=value
        }
    }
    return if(delayMs<=0) value else committed?.takeIf{it==value}
}

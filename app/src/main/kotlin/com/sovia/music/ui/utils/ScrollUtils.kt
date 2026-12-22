package com.sovia.music.ui.utils

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*

@Composable
private fun scrollingUp(owner:Any,position:()->Pair<Int,Int>):Boolean {
    var up by remember(owner){mutableStateOf(true)}
    val current by rememberUpdatedState(position)
    LaunchedEffect(owner) {
        var previous=current()
        snapshotFlow{current()}.collect{next->
            up=if(next.first!=previous.first) next.first<previous.first else next.second<=previous.second
            previous=next
        }
    }
    return up
}
@Composable
fun LazyListState.isScrollingUp()=scrollingUp(this){firstVisibleItemIndex to firstVisibleItemScrollOffset}
@Composable
fun LazyGridState.isScrollingUp()=scrollingUp(this){firstVisibleItemIndex to firstVisibleItemScrollOffset}
@Composable
fun ScrollState.isScrollingUp()=scrollingUp(this){0 to value}

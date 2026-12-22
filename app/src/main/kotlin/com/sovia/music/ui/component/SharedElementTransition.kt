package com.sovia.music.ui.component

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.YTItem

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope=compositionLocalOf<SharedTransitionScope?>{null}
val LocalNavAnimatedContentScope=compositionLocalOf<AnimatedVisibilityScope?>{null}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.homeSharedElement(key:String?,cornerRadius:Dp=HomeCardCornerRadius,coverUrl:String?=null):Modifier {
    val identity=key?.takeIf{it.isNotBlank()} ?: return this
    if(identity.startsWith("playlist-")||identity.startsWith("album-")) {
        if(identity.endsWith("-")&&identity.length<=9) return this
        return containerTransformSource(identity,cornerRadius,coverUrl)
    }
    val scope=LocalSharedTransitionScope.current ?: return this
    val visibility=LocalNavAnimatedContentScope.current ?: return this
    return with(scope) {
        this@homeSharedElement.sharedBounds(rememberSharedContentState(key=identity),animatedVisibilityScope=visibility)
    }
}

fun coverTransitionKey(item:YTItem):String? {
    if(item.id.isBlank()) return null
    val prefix=when(item) {
        is AlbumItem->"album-"
        is PlaylistItem->"playlist-"
        else->return null
    }
    return prefix+item.id
}

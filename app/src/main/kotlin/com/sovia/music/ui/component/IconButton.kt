package com.sovia.music.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun ResizableIconButton(@DrawableRes icon:Int,modifier:Modifier=Modifier,color:Color=MaterialTheme.colorScheme.onSurface,
    enabled:Boolean=true,indication:Indication?=null,onClick:()->Unit={}) {
    val interaction=remember{MutableInteractionSource()}
    Image(painterResource(icon),contentDescription=null,colorFilter=ColorFilter.tint(color),
        modifier=modifier.clickable(interactionSource=interaction,indication=indication?:ripple(bounded=false),
            enabled=enabled,role=Role.Button,onClick=onClick).alpha(if(enabled) 1f else 0.5f))
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IconButton(onClick:()->Unit,onLongClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,
    colors:IconButtonColors=IconButtonDefaults.iconButtonColors(),
    interactionSource:MutableInteractionSource=remember{MutableInteractionSource()},content:@Composable ()->Unit) {
    val background=if(enabled) colors.containerColor else colors.disabledContainerColor
    val foreground=if(enabled) colors.contentColor else colors.disabledContentColor
    Box(modifier.minimumInteractiveComponentSize().sizeIn(minWidth=48.dp,minHeight=48.dp).clip(CircleShape)
        .background(background).combinedClickable(onClick=onClick,onLongClick=onLongClick,enabled=enabled,
            role=Role.Button,interactionSource=interactionSource,indication=ripple(bounded=false,radius=24.dp)),
        contentAlignment=Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides foreground,content=content)
    }
}

package com.sovia.music.ui.menu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sovia.music.R

@Composable
fun LoadingScreen(isVisible:Boolean,value:Int) {
    if(!isVisible) return
    Dialog(onDismissRequest={},properties=DialogProperties(
        dismissOnBackPress=false,dismissOnClickOutside=false,
    )) {
        Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Text(stringResource(R.string.progress_percent,value.coerceIn(0,100).toString()),
                color=Color.White,fontSize=26.sp)
        }
    }
}

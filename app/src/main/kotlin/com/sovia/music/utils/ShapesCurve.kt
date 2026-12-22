package com.sovia.music.utils

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val Leading=RoundedCornerShape(topStart=16.dp,topEnd=16.dp,bottomStart=4.dp,bottomEnd=4.dp)
private val Middle=RoundedCornerShape(4.dp)
private val Ending=RoundedCornerShape(topStart=4.dp,topEnd=4.dp,bottomStart=16.dp,bottomEnd=16.dp)
private val Single=RoundedCornerShape(16.dp)
@Composable fun listItemColors():ListItemColors=ListItemDefaults.colors(containerColor=MaterialTheme.colorScheme.surfaceContainerHigh)
fun leadingItemShape():RoundedCornerShape=Leading
fun middleItemShape():RoundedCornerShape=Middle
fun endItemShape():RoundedCornerShape=Ending
fun getGroupedShape(index:Int,count:Int):Shape=when {
    count<=0||index !in 0 until count->Middle
    count==1->Single
    index==0->Leading
    index==count-1->Ending
    else->Middle
}

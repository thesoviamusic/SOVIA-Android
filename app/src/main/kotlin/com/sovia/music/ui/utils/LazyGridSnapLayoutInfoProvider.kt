package com.sovia.music.ui.utils

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import kotlin.math.abs

@ExperimentalFoundationApi
fun SnapLayoutInfoProvider(lazyGridState:LazyGridState,
    positionInLayout:(layoutSize:Float,itemSize:Float)->Float={layoutSize,itemSize->(layoutSize-itemSize)/2f}
):SnapLayoutInfoProvider=object:SnapLayoutInfoProvider {
    override fun calculateApproachOffset(velocity:Float,decayOffset:Float)=0f
    override fun calculateSnapOffset(velocity:Float):Float {
        val layout=lazyGridState.layoutInfo
        var before:Float?=null
        var after:Float?=null
        for(item in layout.visibleItemsInfo) {
            val offset=calculateDistanceToDesiredSnapPosition(layout,item,positionInLayout)
            if(!offset.isFinite()) continue
            if(offset<=0f&&(before==null||offset>before)) before=offset
            if(offset>=0f&&(after==null||offset<after)) after=offset
        }
        return when {
            velocity<0f->before?:after?:0f
            velocity>0f->after?:before?:0f
            else->0f
        }
    }
}
fun calculateDistanceToDesiredSnapPosition(layoutInfo:LazyGridLayoutInfo,item:LazyGridItemInfo,
    positionInLayout:(layoutSize:Float,itemSize:Float)->Float):Float {
    val vertical=layoutInfo.orientation==Orientation.Vertical
    val length=if(vertical) layoutInfo.viewportSize.height else layoutInfo.viewportSize.width
    val itemLength=if(vertical) item.size.height else item.size.width
    val offset=if(vertical) item.offset.y else item.offset.x
    return offset-positionInLayout((length-layoutInfo.beforeContentPadding-layoutInfo.afterContentPadding).coerceAtLeast(0).toFloat(),itemLength.toFloat())
}

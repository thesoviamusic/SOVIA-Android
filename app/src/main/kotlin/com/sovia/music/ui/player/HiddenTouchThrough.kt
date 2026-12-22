package com.sovia.music.ui.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

private object OutsideLayer:Shape {
    override fun createOutline(size:Size,layoutDirection:LayoutDirection,density:Density):Outline {
        // Always outside the local bounds, regardless of density or layout direction.
        val edge=-density.density.coerceAtLeast(1f)
        return Outline.Rectangle(Rect(edge*2,edge*2,edge,edge))
    }
}

internal fun GraphicsLayerScope.letTouchesThroughWhenHidden() {
    if(!alpha.isFinite()||alpha<0.01f) {
        shape=OutsideLayer
        clip=true
    }
}

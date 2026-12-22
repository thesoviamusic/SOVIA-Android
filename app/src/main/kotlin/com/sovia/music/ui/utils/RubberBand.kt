package com.sovia.music.ui.utils

import kotlin.math.abs
import kotlin.math.sign

// the iphone's rubber band: the further past the end, the less each move adds, never more than reach
internal fun rubberBand(over: Float, reach: Float): Float {
    if (!over.isFinite() || !reach.isFinite() || reach <= 0f || over == 0f) return 0f
    val distance = abs(over).toDouble() * 0.55
    return (sign(over) * (distance / (distance + reach)) * reach).toFloat()
}

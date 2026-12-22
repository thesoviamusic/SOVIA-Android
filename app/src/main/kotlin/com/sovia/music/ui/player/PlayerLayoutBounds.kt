package com.sovia.music.ui.player

/** Pixel-space bounds for the draggable cover, controls and card. */
internal data class PlayerLayoutBounds(
    val minimumShift: Float = 0f,
    val maximumShift: Float = 0f,
    val freeTravel: Float = 0f,
    val maximumGrowth: Float = 0f,
) {
    fun growthLimit(): Float =
        (freeTravel - minimumShift).coerceIn(0f, maximumGrowth)

    fun cardGrowth(requested: Float, enabled: Boolean): Float =
        if (enabled) finite(requested).coerceIn(0f, growthLimit()) else 0f

    fun controlLimit(cardGrowth: Float): Float =
        minOf(maximumShift, freeTravel - cardGrowth).coerceAtLeast(minimumShift)

    fun controlOffset(requested: Float, cardGrowth: Float, enabled: Boolean): Float =
        if (enabled) finite(requested).coerceIn(minimumShift, controlLimit(cardGrowth)) else 0f

    companion object {
        private fun finite(v: Float): Float = if (v.isFinite()) v else 0f

        fun calculate(
            roomPx: Float,
            minimumGapPx: Float,
            heightPx: Float,
            defaultCover: Float,
            minimumCover: Float,
            maximumCover: Float,
            growthCapPx: Float,
        ): PlayerLayoutBounds {
            val height = finite(heightPx).coerceAtLeast(0f)
            val upper = finite((minimumCover - defaultCover) * height)
            val lower = finite((maximumCover - defaultCover) * height)
            return PlayerLayoutBounds(
                minimumShift = minOf(upper, lower),
                maximumShift = maxOf(upper, lower),
                freeTravel = finite((finite(roomPx) - finite(minimumGapPx)) * 2f).coerceAtLeast(0f),
                maximumGrowth = finite(growthCapPx).coerceAtLeast(0f),
            )
        }
    }
}

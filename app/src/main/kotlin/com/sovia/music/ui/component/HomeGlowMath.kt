package com.sovia.music.ui.component

import kotlin.math.roundToInt

/** Artwork color and gradient policy, independent of bitmap loading and Compose. */
internal object HomeGlowMath {
    const val StopCount = 12
    const val ReachFraction = 0.95f
    data class Swatch(val population: Int, val hue: Float, val saturation: Float, val lightness: Float)
    data class Tone(val hue: Float, val saturation: Float, val lightness: Float)

    fun tone(swatches: List<Swatch>): Tone? {
        val valid = swatches.filter {
            it.population >= 0 && it.hue.isFinite() &&
                it.saturation.isFinite() && it.lightness.isFinite()
        }
        val dominant = valid.maxByOrNull { it.population } ?: return null
        var chosen: Swatch? = null
        for (candidate in valid) {
            if (candidate.population < dominant.population / 6 ||
                candidate.saturation < 0.2f || candidate.lightness !in 0.08f..0.9f) continue
            if (chosen == null || candidate.population > chosen.population) chosen = candidate
        }
        val base = chosen ?: dominant
        return Tone(base.hue, base.saturation.coerceIn(0f,0.6f),
            base.lightness.coerceIn(0.2f,0.32f))
    }

    fun alphaStops(alpha: Float): IntArray {
        val peak = (if (alpha.isFinite()) alpha.coerceIn(0f,1f) else 0f) * 0.9f * 255f
        return IntArray(StopCount + 1) { index ->
            val t = index.toFloat() / StopCount
            // Cubic easing: zero slope at the center and the outer boundary.
            val falloff = (1f - t) * (1f - t) * (1f + 2f * t)
            (peak * falloff).roundToInt().coerceIn(0,255)
        }
    }

    fun <T : Any> pair(first: T?, second: T?): Pair<T,T>? {
        val left = first ?: second ?: return null
        return left to (second ?: left)
    }
}

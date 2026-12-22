package com.sovia.music.ui.component

import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import java.util.LinkedHashMap
import kotlin.math.roundToInt

/**
 * High-performance RenderEffect cache for Compose.
 *
 * On Android 12-14 (API 31-34), HWUI applies Gaussian blurs at full layer resolution.
 * If radius is large (>54f), Skia cannot compute the convolution in a single pass,
 * causing multi-pass FBO buffer allocations and GPU fill-rate pipeline stalls.
 * On Android 15-16 (API 35+), HWUI has hardware pyramid downsampling and handles
 * arbitrary radii smoothly.
 *
 * This cache:
 * 1. Clamps extreme radii on API <= 34 to 54f by default to avoid multi-pass GPU stalls.
 * 2. Quantizes radii to prevent thousands of native SkImageFilter allocations.
 * 3. Returns null for radius <= 0.5f to immediately free offscreen layer overhead.
 */
object BlurEffectCache {
    private val composeCache = BoundedCache<RenderEffect>()
    private val nativeCache = BoundedCache<android.graphics.RenderEffect>()

    private class BoundedCache<T> : LinkedHashMap<Int, T>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, T>?): Boolean = size > 128
    }

    /**
     * Retrieves or creates a cached Compose RenderEffect.
     * On Android 12-14 (API <= 34), blurs > 54f can cause multi-pass GPU FBO stalls,
     * so they are clamped unless [allowLargeRadius] is explicitly enabled.
     * On Android 15/16 (API 35+), full radius is preserved with HW pyramid downsampling.
     */
    fun get(
        radius: Float,
        tileMode: Shader.TileMode = Shader.TileMode.CLAMP,
        allowLargeRadius: Boolean = false,
    ): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !radius.isFinite() || radius <= 0.5f) {
            return null
        }

        val effectiveRadius = if (Build.VERSION.SDK_INT <= 34 && !allowLargeRadius) {
            radius.coerceAtMost(54f)
        } else {
            radius.coerceAtMost(512f)
        }

        val quant = when {
            effectiveRadius <= 16f -> 0.5f
            effectiveRadius <= 32f -> 1.0f
            effectiveRadius <= 64f -> 2.0f
            else -> 4.0f
        }
        val step = (effectiveRadius / quant).roundToInt().coerceAtLeast(1)
        val key = (step * 100) + (quant * 10).toInt() + tileMode.ordinal

        return synchronized(composeCache) {
            composeCache.get(key)?.let { return@synchronized it }
            val r = step * quant
            android.graphics.RenderEffect
                .createBlurEffect(r, r, tileMode)
                .asComposeRenderEffect().also { composeCache.put(key, it) }
        }
    }

    /** a blur on a thing itself (a lyric line, a morphing title, a menu row), gone while element blur is off */
    fun element(
        radius: Float,
        tileMode: Shader.TileMode = Shader.TileMode.CLAMP,
    ): RenderEffect? = if (com.sovia.music.ui.utils.AppMotion.elementBlur) get(radius, tileMode) else null

    /** The radius [get] actually blurs by: clamped on API <= 34 unless [allowLargeRadius]. */
    fun effectiveRadius(radius: Float, allowLargeRadius: Boolean = false): Float =
        if (!radius.isFinite() || radius <= 0f) 0f else if (Build.VERSION.SDK_INT <= 34 && !allowLargeRadius) radius.coerceAtMost(54f) else radius.coerceAtMost(512f)

    /** [radius] rounded to the step [get] caches by, so a cache keyed on it matches [get]'s. */
    fun quantize(radius: Float): Float {
        if (!radius.isFinite() || radius <= 0f) return 0f
        val bounded = radius.coerceAtMost(512f)
        val quant = when {
            bounded <= 16f -> 0.5f
            bounded <= 32f -> 1.0f
            bounded <= 64f -> 2.0f
            else -> 4.0f
        }
        return (bounded / quant).roundToInt().coerceAtLeast(1) * quant
    }

    /**
     * Retrieves or creates a cached android.graphics.RenderEffect for View/TextureView.
     */
    fun getNative(
        radius: Float,
        tileMode: Shader.TileMode = Shader.TileMode.CLAMP
    ): android.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !radius.isFinite() || radius <= 0.5f) {
            return null
        }

        val effectiveRadius = if (Build.VERSION.SDK_INT <= 34) {
            radius.coerceAtMost(54f)
        } else {
            radius.coerceAtMost(512f)
        }

        val quant = when {
            effectiveRadius <= 16f -> 0.5f
            effectiveRadius <= 32f -> 1.0f
            effectiveRadius <= 64f -> 2.0f
            else -> 4.0f
        }
        val step = (effectiveRadius / quant).roundToInt().coerceAtLeast(1)
        val key = (step * 100) + (quant * 10).toInt() + tileMode.ordinal

        return synchronized(nativeCache) {
            nativeCache.get(key)?.let { return@synchronized it }
            val r = step * quant
            android.graphics.RenderEffect.createBlurEffect(r, r, tileMode).also { nativeCache.put(key, it) }
        }
    }

    // drops cached native render effects when the ui hides so skia filters aren't pinned in ram
    fun clear() {
        synchronized(composeCache) { composeCache.clear() }
        synchronized(nativeCache) { nativeCache.clear() }
    }
}

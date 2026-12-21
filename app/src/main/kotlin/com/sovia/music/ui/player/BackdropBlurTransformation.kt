// BackdropBlurTransformation.kt

package com.sovia.music.ui.player

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.createBitmap
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.max
import kotlin.math.roundToInt

class BackdropBlurTransformation(private val radiusPx: Int) : Transformation() {

    override val cacheKey: String = "${this::class.qualifiedName}-$radiusPx"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (radiusPx <= 0) return input
        val width = input.width
        val height = input.height
        if (width <= 1 || height <= 1) return input

        val pixels = IntArray(width * height)
        input.getPixels(pixels, 0, width, 0, 0, width, height)
        boxBlurPixels(pixels, width, height, radiusPx)

        val output = createBitmap(width, height, input.config ?: Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return output
    }
}

/**
 * Three separable box passes approximate a Gaussian. Keep intermediate values at
 * full precision so dim details are not erased by six successive integer divisions.
 */
internal fun boxBlurPixels(pixels: IntArray, width: Int, height: Int, radius: Int) {
    if (radius <= 0 || width <= 0 || height <= 0 || (width == 1 && height == 1)) return
    require(width.toLong() * height == pixels.size.toLong())
    val plane = DoubleArray(pixels.size)
    val prefix = DoubleArray(maxOf(width, height) + 1)
    val result = IntArray(pixels.size)

    fun sweep(lines: Int, length: Int, lineStep: Int, pixelStep: Int) {
        val r = minOf(radius, length - 1)
        if (r == 0) return
        val divisor = 2.0 * r + 1
        repeat(lines) { line ->
            val start = line * lineStep
            prefix[0] = 0.0
            for (i in 0 until length) prefix[i + 1] = prefix[i] + plane[start + i * pixelStep]
            val first = plane[start]
            val last = plane[start + (length - 1) * pixelStep]
            for (i in 0 until length) {
                val lo = i - r
                val hi = i.toLong() + r
                val begin = maxOf(0, lo)
                val end = minOf(length.toLong() - 1, hi).toInt()
                val sum = prefix[end + 1] - prefix[begin] +
                    maxOf(0, -lo) * first + maxOf(0L, hi - length + 1) * last
                plane[start + i * pixelStep] = sum / divisor
            }
        }
    }

    for (shift in intArrayOf(0, 8, 16, 24)) {
        for (i in pixels.indices) plane[i] = ((pixels[i] ushr shift) and 255).toDouble()
        repeat(3) {
            sweep(height, width, width, 1)
            sweep(width, height, 1, width)
        }
        for (i in result.indices) {
            val value = Math.round(plane[i]).coerceIn(0L, 255L).toInt()
            result[i] = result[i] or (value shl shift)
        }
    }
    result.copyInto(pixels)
}

// builds a small coil-cached blurred image request for api < 31 so static module backgrounds blur once off the main thread
@Composable
internal fun rememberFallbackBlurredImage(model: Any?, blurDp: Float, targetPx: Int = 192): Any? {
    val context = LocalContext.current
    val radiusPx = (blurDp * 0.45f).roundToInt().coerceIn(2, 24)
    return remember(context, model, radiusPx, targetPx) {
        if (model == null) null else buildFallbackBlurredRequest(context, model, radiusPx, targetPx)
    }
}

internal fun buildFallbackBlurredRequest(context: Context, model: Any, radiusPx: Int, targetPx: Int = 192): ImageRequest =
    ImageRequest.Builder(context)
        .data(model)
        .allowHardware(false)
        .transformations(BackdropBlurTransformation(radiusPx))
        .size(Size(targetPx, targetPx))
        .build()

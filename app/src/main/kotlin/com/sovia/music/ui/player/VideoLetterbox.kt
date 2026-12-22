package com.sovia.music.ui.player

import kotlin.math.abs
import kotlin.math.min

internal sealed interface AxisReading {
    data object Unknown : AxisReading
    data class Inset(val inset: Float) : AxisReading
}

internal data class FrameReading(val vertical: AxisReading, val horizontal: AxisReading)

/** Builds row and column luminance profiles in a single traversal of the frame. */
internal object VideoLetterbox {
    const val MAX_INSET = 0.4f
    private val unknown = FrameReading(AxisReading.Unknown, AxisReading.Unknown)

    private class Profile(val length: Int, val span: Int) {
        val dark = IntArray(length)
        val bright = IntArray(length)
        val energy = LongArray(length)

        fun add(index: Int, luma: Int) {
            if (luma <= 26) dark[index]++
            if (luma >= 44) bright[index]++
            energy[index] += luma.toLong()
        }

        fun black(i: Int): Boolean =
            dark[i].toFloat() / span >= 0.96f && energy[i].toFloat() / span <= 16f

        fun mostlyBlack(i: Int): Boolean = dark[i].toFloat() / span >= 0.6f

        fun picture(i: Int): Boolean =
            bright[i].toFloat() / span >= 0.1f || energy[i].toFloat() / span >= 34f
    }

    fun analyze(pixels: IntArray, width: Int, height: Int): FrameReading {
        if (width < 8 || height < 8) return unknown
        val count = width.toLong() * height
        if (count > pixels.size.toLong()) return unknown

        val vertical = Profile(height, width)
        val horizontal = Profile(width, height)
        var illuminated = 0
        var offset = 0
        for (row in 0 until height) {
            for (column in 0 until width) {
                val argb = pixels[offset++]
                val red = (argb ushr 16) and 255
                val green = (argb ushr 8) and 255
                val blue = argb and 255
                val luma = (77 * red + 150 * green + 29 * blue) ushr 8
                vertical.add(row, luma)
                horizontal.add(column, luma)
                if (luma >= 44) illuminated++
            }
        }
        if (illuminated < count.toFloat() * 0.01f) return unknown
        return FrameReading(classify(vertical), classify(horizontal))
    }

    private fun boundary(p: Profile, reverse: Boolean): Int {
        fun line(distance: Int): Int = if (reverse) p.length - 1 - distance else distance
        val interruptionLimit = maxOf(1, (p.length * 0.06f).toInt())
        var confirmed = 0
        for (distance in 0 until p.length) {
            val index = line(distance)
            when {
                p.black(index) -> confirmed = distance + 1
                !p.mostlyBlack(index) || distance - confirmed >= interruptionLimit -> break
            }
        }
        if (confirmed > p.length * MAX_INSET) return -1
        if (confirmed < 2) return 0
        val probeLimit = min(p.length, confirmed + 3)
        return if ((confirmed until probeLimit).any { p.picture(line(it)) }) confirmed else -1
    }

    private fun classify(p: Profile): AxisReading {
        val first = boundary(p, false)
        val last = boundary(p, true)
        return when {
            first == 0 || last == 0 -> AxisReading.Inset(0f)
            first < 0 || last < 0 -> AxisReading.Unknown
            abs(first - last) > maxOf(3f, maxOf(first, last) * 0.2f) -> AxisReading.Unknown
            else -> AxisReading.Inset(((min(first, last) + 1).toFloat() / p.length).coerceAtMost(MAX_INSET))
        }
    }
}

/** A fixed-size timestamped observation ring, without allocating a list per frame. */
internal class LetterboxStabilizer(
    private val samplesToZoomIn: Int = 3,
    private val samplesToZoomOut: Int = 2,
    private val tolerance: Float = 0.015f,
    private val maxSampleAgeMs: Long = 2_500L,
) {
    init {
        require(samplesToZoomIn > 0 && samplesToZoomOut > 0)
        require(tolerance.isFinite() && tolerance >= 0f && maxSampleAgeMs >= 0L)
    }

    var inset: Float = 0f
        private set

    private val capacity = maxOf(samplesToZoomIn, samplesToZoomOut)
    private val times = LongArray(capacity)
    private val values = FloatArray(capacity)
    private var head = 0
    private var count = 0
    private var previousTime: Long? = null

    fun offer(reading: AxisReading, nowMs: Long): Boolean {
        // A clock discontinuity must not carry evidence from a future timestamp.
        if (previousTime?.let { nowMs < it } == true) count = 0
        previousTime = nowMs
        while (count > 0) {
            val oldest = (head - count + capacity) % capacity
            val age = nowMs - times[oldest]
            if (age >= 0 && age <= maxSampleAgeMs) break
            count--
        }
        if (reading !is AxisReading.Inset || !reading.inset.isFinite() ||
            reading.inset !in 0f..VideoLetterbox.MAX_INSET) return false

        values[head] = reading.inset
        times[head] = nowMs
        head = (head + 1) % capacity
        count = minOf(capacity, count + 1)
        val upward = reading.inset > inset
        val needed = if (upward) samplesToZoomIn else samplesToZoomOut
        if (count < needed) return false

        var low = Float.POSITIVE_INFINITY
        var high = Float.NEGATIVE_INFINITY
        for (back in 1..needed) {
            val value = values[(head - back + capacity) % capacity]
            if (if (upward) value - inset <= tolerance else inset - value <= tolerance) return false
            low = minOf(low, value)
            high = maxOf(high, value)
        }
        if (high - low > tolerance) return false
        inset = high
        return true
    }
}

internal data class VideoTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
) {
    companion object {
        val Identity = VideoTransform(1f, 1f, 0f, 0f)
    }
}

/**
 * Scale and translation, applied about the view's top-left corner, that take a video stretched
 * to fill a [viewWidth] x [viewHeight] view and show it at its real [videoAspect], centre-cropped
 * so the picture inside the bars ([insetX] per side horizontally, [insetY] vertically) covers
 * the whole view. With no bars this is the same as a plain centre-crop.
 */
internal fun videoCropTransform(
    viewWidth: Float,
    viewHeight: Float,
    videoAspect: Float,
    insetX: Float,
    insetY: Float,
    // at most this share of the picture is cut away to fill the view; past it the picture shrinks and leaves room round it
    maxLoss: Float = 1f,
): VideoTransform {
    if (!viewWidth.isFinite() || !viewHeight.isFinite() || viewWidth <= 0f || viewHeight <= 0f) {
        return VideoTransform.Identity
    }
    val w = viewWidth.toDouble()
    val h = viewHeight.toDouble()
    val aspect = if (videoAspect.isFinite() && videoAspect > 0f) videoAspect.toDouble() else w / h
    fun visible(inset: Float): Double {
        val safe = if (inset.isFinite()) inset.coerceIn(0f, VideoLetterbox.MAX_INSET) else 0f
        return 1.0 - 2.0 * safe
    }
    val visibleX = visible(insetX)
    val visibleY = visible(insetY)
    val contentWidth = aspect * visibleX
    val contentHeight = visibleY
    val required = maxOf(w / contentWidth, h / contentHeight)
    val retained = if (maxLoss.isFinite()) (1f - maxLoss).coerceIn(0.01f, 1f).toDouble() else 1.0
    val allowed = minOf(w / (retained * contentWidth), h / (retained * contentHeight))
    val scale = minOf(required, allowed)
    val fullWidth = scale * aspect
    val fullHeight = scale
    val sx = (fullWidth / w).toFloat()
    val sy = (fullHeight / h).toFloat()
    val tx = ((w - fullWidth) * 0.5).toFloat()
    val ty = ((h - fullHeight) * 0.5).toFloat()
    if (!sx.isFinite() || !sy.isFinite() || !tx.isFinite() || !ty.isFinite()) return VideoTransform.Identity
    return VideoTransform(sx, sy, tx, ty)
}

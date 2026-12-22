package com.sovia.music.crossmix

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import kotlin.math.roundToInt

/** Version seven remains readable by older builds. Invalid sizes are rejected, never truncated. */
internal object AnalysisCacheCodec {
    const val VERSION = 7
    const val MAX_BYTES = 8L * 1024 * 1024
    private const val MAX_ARRAY = 200_000

    private fun DataInputStream.size(): Int = readInt().also {
        if (it !in 0..MAX_ARRAY) throw IOException("Invalid analysis array length")
    }
    private fun DataInputStream.longs() = LongArray(size()) { readLong() }
    private fun DataInputStream.ints() = IntArray(size()) { readInt() }
    private fun DataInputStream.floats() = FloatArray(size()) {
        readFloat().also { if (!it.isFinite()) throw IOException("Invalid analysis sample") }
    }

    private fun DataOutputStream.array(values: LongArray) {
        require(values.size <= MAX_ARRAY)
        writeInt(values.size)
        for (value in values) writeLong(value)
    }
    private fun DataOutputStream.array(values: IntArray) {
        require(values.size <= MAX_ARRAY)
        writeInt(values.size)
        for (value in values) writeInt(value)
    }
    private fun DataOutputStream.array(values: FloatArray) {
        require(values.size <= MAX_ARRAY)
        writeInt(values.size)
        for (value in values) writeFloat(value)
    }

    fun readBpm(input: DataInputStream): Int? = with(input) {
        if (readInt() != VERSION) return null
        if (readLong() < 0) return null
        readBoolean()
        val bpm = readFloat()
        val confidence = readFloat()
        val beats = size()
        return bpm.takeIf { it.isFinite() && it > 0 && confidence.isFinite() &&
            confidence >= 0.35f && beats >= 16 }?.roundToInt()
    }

    fun decode(input: DataInputStream): TrackAnalysis? = with(input) {
        if (readInt() != VERSION) return null
        val result = TrackAnalysis(
            analyzedMs = readLong(),
            complete = readBoolean(),
            bpm = readFloat().takeUnless { it.isNaN() },
            bpmConfidence = readFloat(),
            beatsMs = longs(),
            barBeats = ints(),
            sectionBars = ints(),
            key = readUTF().ifBlank { null },
            keyConfidence = readFloat(),
            leadingSilenceEndMs = readLong(),
            trailingSilenceStartMs = readLong(),
            energy = floats(),
            bass = floats(),
            brightness = floats(),
            vibe = Vibe(readFloat(), readFloat(), readFloat(), readFloat(), readBoolean()),
            vocal = floats(),
            waveform = floats(),
        )
        if (!valid(result)) return null
        result
    }

    private fun valid(value: TrackAnalysis): Boolean {
        if (value.analyzedMs < 0 || value.leadingSilenceEndMs < 0 ||
            value.trailingSilenceStartMs < 0) return false
        if (value.bpm?.let { !it.isFinite() || it <= 0f } == true) return false
        if (!value.bpmConfidence.isFinite() || !value.keyConfidence.isFinite()) return false
        if (value.beatsMs.any { it < 0 } ||
            (1 until value.beatsMs.size).any { value.beatsMs[it] < value.beatsMs[it - 1] }) return false
        if (value.barBeats.any { it !in value.beatsMs.indices } ||
            value.sectionBars.any { it !in value.barBeats.indices }) return false
        val v = value.vibe
        return listOf(v.energy,v.danceability,v.brightness,v.bassWeight).all { it.isFinite() }
    }

    fun encode(output: DataOutputStream, value: TrackAnalysis) = with(output) {
        require(valid(value))
        writeInt(VERSION)
        writeLong(value.analyzedMs)
        writeBoolean(value.complete)
        writeFloat(value.bpm ?: Float.NaN)
        writeFloat(value.bpmConfidence)
        array(value.beatsMs)
        array(value.barBeats)
        array(value.sectionBars)
        writeUTF(value.key.orEmpty())
        writeFloat(value.keyConfidence)
        writeLong(value.leadingSilenceEndMs)
        writeLong(value.trailingSilenceStartMs)
        array(value.energy)
        array(value.bass)
        array(value.brightness)
        writeFloat(value.vibe.energy)
        writeFloat(value.vibe.danceability)
        writeFloat(value.vibe.brightness)
        writeFloat(value.vibe.bassWeight)
        writeBoolean(value.vibe.minor)
        array(value.vocal)
        array(value.waveform)
    }
}

package com.sovia.music.playback.audio

import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.sovia.music.eq.audio.CustomEqualizerAudioProcessor
import com.sovia.music.eq.audio.EightDAudioProcessor
import com.sovia.music.eq.audio.LoudnessAudioProcessor
import com.sovia.music.eq.audio.ReverbAudioProcessor
import com.sovia.music.eq.audio.SpatialAudioProcessor
import com.sovia.music.eq.audio.StageAudioProcessor
import com.sovia.music.eq.mixer.MixerAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
@Suppress("DEPRECATION")
class AudioFxChainProcessor(
    private val eq: CustomEqualizerAudioProcessor,
    private val mixer: MixerAudioProcessor,
    private val stage: StageAudioProcessor,
    private val spatial: SpatialAudioProcessor,
    private val reverb: ReverbAudioProcessor,
    private val loudness: LoudnessAudioProcessor,
    private val eightD: EightDAudioProcessor,
    private val silence: SilenceDetectorAudioProcessor,
    private val haptic: HapticAudioProcessor,
    private val crossmix: CrossmixTransitionAudioProcessor,
) : AudioProcessor {
    private class Node(val processor: AudioProcessor, val bypass: () -> Boolean,
        val inspect: ((ByteBuffer) -> Unit)? = null, val onBypass: ((Int) -> Unit)? = null)

    private val nodes = listOf(
        Node(eq, { false }),
        Node(mixer, mixer::canBypass),
        Node(stage, stage::canBypass),
        Node(spatial, spatial::canBypass),
        Node(reverb, reverb::canBypass),
        Node(loudness, loudness::canBypass),
        Node(eightD, eightD::canBypass),
        Node(silence, silence::canBypass, silence::inspect),
        Node(haptic, haptic::canBypass, haptic::inspect),
        Node(crossmix, crossmix::canBypass, onBypass = crossmix::advanceIdleClock),
    )
    private var pending = emptyList<Node>()
    private var active = emptyList<Node>()
    private var storage = EMPTY
    private var output = EMPTY
    private var ended = false

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        var format = inputAudioFormat
        val configured = ArrayList<Node>(nodes.size)
        for (node in nodes) {
            val result = try { node.processor.configure(format) }
                catch (_: AudioProcessor.UnhandledAudioFormatException) { AudioProcessor.AudioFormat.NOT_SET }
            if (result != AudioProcessor.AudioFormat.NOT_SET && node.processor.isActive()) {
                configured.add(node)
                format = result
            }
        }
        pending = configured
        return if (pending.isEmpty()) AudioProcessor.AudioFormat.NOT_SET else format
    }

    override fun isActive() = pending.isNotEmpty()

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) {
            if (ended && active.firstOrNull()?.processor === eq && !eq.isEnded()) {
                eq.queueInput(inputBuffer)
                val tail = eq.getOutput()
                if (tail.hasRemaining()) output = dispatch(tail, 1, true)
            }
            return
        }
        output = dispatch(inputBuffer, 0, false)
    }

    private fun dispatch(input: ByteBuffer, first: Int, ownedInput: Boolean): ByteBuffer {
        var data = input
        var owned = ownedInput
        for (i in first until active.size) {
            if (!data.hasRemaining()) break
            val node = active[i]
            if (node.bypass()) {
                node.onBypass?.invoke(data.remaining())
            } else if (node.inspect != null) {
                node.inspect.invoke(data)
            } else {
                node.processor.queueInput(data)
                data = node.processor.output
                owned = true
            }
        }
        if (owned) return data
        if (storage.capacity() < data.remaining()) {
            storage = ByteBuffer.allocateDirect(data.remaining()).order(ByteOrder.nativeOrder())
        }
        storage.clear()
        storage.put(data)
        storage.flip()
        return storage
    }

    override fun queueEndOfStream() {
        if (ended) return
        ended = true
        active.forEach { it.processor.queueEndOfStream() }
    }

    override fun getOutput(): ByteBuffer {
        val ready = output
        output = EMPTY
        return ready
    }

    override fun isEnded(): Boolean =
        ended && (active.firstOrNull()?.processor !== eq || eq.isEnded()) && output === EMPTY

    @Deprecated("Deprecated in Java")
    override fun flush() {
        output = EMPTY
        ended = false
        active = pending
        active.forEach { it.processor.flush() }
    }

    override fun reset() {
        output = EMPTY
        storage = EMPTY
        ended = false
        pending = emptyList()
        active = emptyList()
        nodes.forEach { it.processor.reset() }
    }

    private companion object {
        val EMPTY: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}

package com.sovia.music.crossmix

import java.io.*
import java.nio.ShortBuffer
import org.junit.Assert.*
import org.junit.Test

class SoviaAnalysisCacheTest {
    private fun fixture() = TrackAnalysis(
        analyzedMs=12_000,complete=true,bpm=120f,bpmConfidence=0.8f,
        beatsMs=LongArray(24){it*500L},barBeats=intArrayOf(0,4,8,12,16,20),
        sectionBars=intArrayOf(0,4),key="C",keyConfidence=0.6f,
        leadingSilenceEndMs=0,trailingSilenceStartMs=12_000,
        energy=floatArrayOf(0.4f),bass=floatArrayOf(0.3f),brightness=floatArrayOf(0.5f),
        vibe=Vibe(0.4f,0.5f,0.6f,0.3f,false),waveform=floatArrayOf(0.2f,0.8f),
    )
    @Test fun versionSevenRoundTrip() {
        val bytes=ByteArrayOutputStream()
        val original=fixture()
        DataOutputStream(bytes).use { AnalysisCacheCodec.encode(it,original) }
        val data=bytes.toByteArray()
        val decoded=DataInputStream(ByteArrayInputStream(data)).use(AnalysisCacheCodec::decode)!!
        assertEquals(original.bpm,decoded.bpm)
        assertArrayEquals(original.beatsMs,decoded.beatsMs)
        assertArrayEquals(original.waveform,decoded.waveform,0f)
        assertEquals(120,DataInputStream(ByteArrayInputStream(data)).use(AnalysisCacheCodec::readBpm))
    }
    @Test fun rejectsInvalidArrayLength() {
        val data=ByteArrayOutputStream()
        DataOutputStream(data).use {
            it.writeInt(7);it.writeLong(12000);it.writeBoolean(true)
            it.writeFloat(120f);it.writeFloat(0.8f);it.writeInt(Int.MAX_VALUE)
        }
        try {
            DataInputStream(ByteArrayInputStream(data.toByteArray())).use(AnalysisCacheCodec::decode)
            fail("Invalid length accepted")
        } catch (_: IOException) { }
    }
    @Test fun monoConversionIsChunkInvariant() {
        val input=ShortArray(2400){(it%1000-500).toShort()}
        fun convert(chunk: Int): FloatArray {
            val resampler=AnalysisMonoInput(12000)
            val result=ArrayList<Float>()
            for(start in input.indices step chunk) {
                val n=minOf(chunk,input.size-start)
                resampler.push(ShortBuffer.wrap(input,start,n),2,48000) { block,count ->
                    for(i in 0 until count) result.add(block[i])
                }
            }
            return result.toFloatArray()
        }
        assertArrayEquals(convert(2400),convert(100),0f)
    }
}

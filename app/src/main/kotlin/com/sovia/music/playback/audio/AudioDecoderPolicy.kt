package com.sovia.music.playback.audio

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo

@UnstableApi
object AudioDecoderPolicy {
    fun sourceBitDepth(format: Format?): Int? {
        val f = format ?: return null
        val declared = when (f.pcmEncoding) {
            C.ENCODING_PCM_8BIT -> 8
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_16BIT_BIG_ENDIAN -> 16
            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32
            else -> null
        }
        return declared ?: when (f.sampleMimeType) {
            MimeTypes.AUDIO_FLAC -> flacBitDepth(f.initializationData)
            MimeTypes.AUDIO_ALAC -> alacBitDepth(f.initializationData)
            else -> null
        }
    }

    private fun isLossless(mime: String?) = mime == MimeTypes.AUDIO_FLAC || mime == MimeTypes.AUDIO_ALAC

    fun shouldRequestFloat(format: Format?): Boolean {
        if (format == null) return false
        return sourceBitDepth(format)?.let { it > 16 } ?: isLossless(format.sampleMimeType)
    }

    fun shouldRequestFloatForMediaCodec(format: Format?): Boolean =
        (sourceBitDepth(format) ?: 0) > 16

    fun isStandardSoftwareDecoder(codecName: String): Boolean =
        codecName.startsWith("c2.android.", true) || codecName.startsWith("omx.google.", true)

    fun isSamsungVendorDecoder(codecName: String): Boolean =
        codecName.startsWith("c2.sec.", true) || codecName.startsWith("omx.sec.", true)

    fun isVendorLosslessDecoder(codecName: String): Boolean = !isStandardSoftwareDecoder(codecName)

    fun selectDecoders(mimeType: String, decoders: List<MediaCodecInfo>, hasFfmpegFallback: Boolean): List<MediaCodecInfo> =
        selectDecodersByName(mimeType, decoders, hasFfmpegFallback) { it.name }

    internal fun <T> selectDecodersByName(
        mimeType: String, decoders: List<T>, hasFfmpegFallback: Boolean, nameOf: (T) -> String,
    ): List<T> {
        if (!isLossless(mimeType)) return decoders
        val preferred = decoders.filter { isStandardSoftwareDecoder(nameOf(it)) }
        if (preferred.size == decoders.size) return decoders
        if (hasFfmpegFallback) return preferred
        return decoders.sortedBy { if (isStandardSoftwareDecoder(nameOf(it))) 0 else 1 }
    }

    internal fun flacBitDepth(initializationData: List<ByteArray>): Int? =
        initializationData.firstNotNullOfOrNull(CodecHeaderReader::flacDepth)

    internal fun alacBitDepth(initializationData: List<ByteArray>): Int? =
        initializationData.firstNotNullOfOrNull(CodecHeaderReader::alacDepth)
}

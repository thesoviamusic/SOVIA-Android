package com.sovia.music.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.sovia.music.db.entities.FormatEntity
import java.util.Locale

data class StreamFacts(
    val codec:String?=null,
    val sampleRate:Int?=null,
    val fromModule:Boolean=false,
) {
    fun describe(youtubeFormat:FormatEntity?):String? {
        val bitrate=if(fromModule) null else youtubeFormat?.bitrate?.takeIf{it>0}
        val measure=bitrate?.let{"${(it.toLong()+500)/1000} kbps"}
            ?: sampleRate?.takeIf{it>0}?.let{String.format(Locale.US,"%.1f kHz",it/1000.0)}
        return listOfNotNull(codec?.takeUnless{it.isBlank()},measure).joinToString(" · ").ifEmpty{null}
    }
    companion object {
        private val mimeNames=mapOf(
            MimeTypes.AUDIO_OPUS to "OPUS",MimeTypes.AUDIO_FLAC to "FLAC",
            MimeTypes.AUDIO_ALAC to "ALAC",MimeTypes.AUDIO_E_AC3_JOC to "DOLBY ATMOS",
            MimeTypes.AUDIO_E_AC3 to "E-AC-3",MimeTypes.AUDIO_AC3 to "AC-3",
            MimeTypes.AUDIO_AC4 to "AC-4",MimeTypes.AUDIO_AAC to "AAC",
            MimeTypes.AUDIO_VORBIS to "VORBIS",MimeTypes.AUDIO_MPEG to "MP3",
            MimeTypes.AUDIO_RAW to "PCM",MimeTypes.AUDIO_WAV to "PCM",
        )
        fun codecOf(mimeType:String?,codecs:String?=null):String? {
            val mime=mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
            val tag=codecs?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if(mime==MimeTypes.AUDIO_E_AC3_JOC || tag=="ec+3") return "DOLBY ATMOS"
            if(tag=="mp4a.40.5"||tag=="mp4a.40.29") return "HE-AAC"
            val actual=when {
                tag.startsWith("opus")->"OPUS"
                tag=="flac"->"FLAC"
                tag=="alac"->"ALAC"
                tag=="ec-3"->"E-AC-3"
                tag=="ac-3"->"AC-3"
                tag.startsWith("ac-4")->"AC-4"
                tag.startsWith("mp4a")->"AAC"
                tag=="vorbis"->"VORBIS"
                tag=="mp3"->"MP3"
                else->null
            }
            return mimeNames[mime] ?: actual ?: when(mime) {
                "audio/webm"->"OPUS"
                "audio/mp4"->"AAC"
                else->null
            }
        }
        fun of(format:FormatEntity)=StreamFacts(codecOf(format.mimeType,format.codecs),format.sampleRate?.takeIf{it>0})
        @OptIn(UnstableApi::class)
        fun selectedAudio(tracks:Tracks):Format? {
            return tracks.groups.asSequence().filter{it.type==C.TRACK_TYPE_AUDIO}
                .mapNotNull{group->(0 until group.length).firstOrNull(group::isTrackSelected)?.let(group::getTrackFormat)}
                .firstOrNull()
        }
    }
}

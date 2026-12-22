package com.sovia.music.playback

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SongTuning @Inject constructor(@ApplicationContext context: Context) {
    data class Tuning(val speed: Float,val pitch: Float)
    private val prefs=context.getSharedPreferences("song_tuning",Context.MODE_PRIVATE)
    private val eqPrefs=context.getSharedPreferences("song_eq",Context.MODE_PRIVATE)
    private val _all=MutableStateFlow(buildMap {
        for((id,raw) in prefs.all) {
            val parts=(raw as? String)?.split(',') ?: continue
            if(parts.size!=2) continue
            val speed=parts[0].toFloatOrNull() ?: continue
            val pitch=parts[1].toFloatOrNull() ?: continue
            val tuning=Tuning(speed,pitch)
            if(valid(tuning)) put(id,tuning)
        }
    })
    val all:StateFlow<Map<String,Tuning>> = _all.asStateFlow()
    private val _eqPresets=MutableStateFlow(buildMap {
        for((id,value) in eqPrefs.all) if(value is String && value.isNotBlank()) put(id,value)
    })
    val eqPresets:StateFlow<Map<String,String>> = _eqPresets.asStateFlow()
    fun of(mediaId:String?):Tuning? = mediaId?.let{_all.value[it]}
    fun eqPresetOf(mediaId:String?):String? = mediaId?.let{_eqPresets.value[it]}

    @Synchronized fun set(mediaId:String,tuning:Tuning) {
        if(mediaId.isBlank() || !valid(tuning)) return
        if(_all.value[mediaId]==tuning) return
        prefs.edit{putString(mediaId,"${tuning.speed},${tuning.pitch}")}
        _all.value=_all.value+(mediaId to tuning)
    }
    @Synchronized fun clear(mediaId:String) {
        prefs.edit{remove(mediaId)}
        _all.value=_all.value-mediaId
    }
    @Synchronized fun setEqPreset(mediaId:String,presetId:String?) {
        if(mediaId.isBlank()) return
        val preset=presetId?.takeUnless{it.isBlank()}
        eqPrefs.edit{if(preset==null) remove(mediaId) else putString(mediaId,preset)}
        _eqPresets.value=if(preset==null) _eqPresets.value-mediaId else _eqPresets.value+(mediaId to preset)
    }
    private fun valid(tuning:Tuning)=tuning.speed.isFinite()&&tuning.pitch.isFinite()&&tuning.speed>0f&&tuning.pitch>0f
}

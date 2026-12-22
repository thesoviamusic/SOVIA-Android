package com.sovia.music.eq

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.sovia.music.eq.audio.CustomEqualizerAudioProcessor
import com.sovia.music.eq.data.ParametricEQ
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(UnstableApi::class)
class EqualizerService @Inject constructor() {
    private val processors=LinkedHashSet<CustomEqualizerAudioProcessor>()
    @Volatile private var current:ParametricEQ?=null

    @Synchronized
    fun addAudioProcessor(processor:CustomEqualizerAudioProcessor) {
        if(!processors.add(processor)) return
        try {update(processor,current)} catch(e:Exception){processors.remove(processor);throw e}
    }
    @Synchronized
    fun removeAudioProcessor(processor:CustomEqualizerAudioProcessor) {processors.remove(processor)}
    @Synchronized
    fun apply(eq:ParametricEQ?) {
        current=eq
        for(processor in processors) update(processor,eq)
    }
    private fun update(processor:CustomEqualizerAudioProcessor,eq:ParametricEQ?) {
        if(eq==null) processor.disable() else processor.applyProfile(eq)
    }
    fun disable()=apply(null)
    fun isEnabled()=current!=null
    @Synchronized fun release(){processors.clear()}
}

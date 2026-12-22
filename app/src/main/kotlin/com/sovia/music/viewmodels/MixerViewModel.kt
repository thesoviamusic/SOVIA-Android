package com.sovia.music.viewmodels

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import com.sovia.music.eq.mixer.MixerStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltViewModel
class MixerViewModel @Inject constructor(val store:MixerStore,@ApplicationContext private val context:Context):ViewModel() {
    val state=store.state
    val presets=store.presets
    suspend fun readScript(uri:Uri):Pair<String,String>? = withContext(Dispatchers.IO) {
        try {
            val data=context.contentResolver.openInputStream(uri)?.use { stream ->
                val output=ByteArrayOutputStream()
                val buffer=ByteArray(16384)
                while(output.size()<=MaxScriptBytes) {
                    val count=stream.read(buffer,0,minOf(buffer.size,MaxScriptBytes+1-output.size()))
                    if(count<0) break
                    if(count==0) {
                        val next=stream.read()
                        if(next<0) break
                        output.write(next)
                    } else output.write(buffer,0,count)
                }
                output.toByteArray()
            } ?: return@withContext null
            if(data.size>MaxScriptBytes) return@withContext null
            val text=data.decodeToString(throwOnInvalidSequence=true)
            if('\u0000' in text) return@withContext null
            val filename=displayName(uri)?.substringBeforeLast('.')?.takeIf{it.isNotBlank()} ?: "Liveprog"
            text to filename
        } catch(e:CancellationException){throw e}
        catch(_:Exception){null}
    }
    suspend fun writeScript(uri:Uri,text:String):Boolean=withContext(Dispatchers.IO) {
        try {
            val data=text.toByteArray(Charsets.UTF_8)
            if(data.size>MaxScriptBytes || '\u0000' in text) return@withContext false
            context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(data)}!=null
        } catch(e:CancellationException){throw e}
        catch(_:Exception){false}
    }
    private fun displayName(uri:Uri):String? =
        context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
            if(it.moveToFirst()) it.getString(0) else null
        }
    companion object {private const val MaxScriptBytes=512*1024}
}

package com.sovia.music.playback

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat

class CallWatcher(private val context:Context,private val onCallChanged:(inCall:Boolean)->Unit) {
    private var cleanup:(()->Unit)?=null
    private var active=false
    private var inCall=false
    private var generation=0L

    fun start() {
        if(active) return
        active=true
        val token=++generation
        try {
            cleanup=if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.S) watchAudioMode(token) else watchPhoneState(token)
            if(cleanup==null) active=false
        } catch(_:Exception) { active=false;cleanup=null;inCall=false }
    }
    fun stop() {
        active=false
        generation++
        val action=cleanup
        cleanup=null
        inCall=false
        try { action?.invoke() } catch(_:Exception) {}
    }
    private fun report(token:Long,value:Boolean) {
        if(!active||generation!=token||value==inCall) return
        inCall=value
        onCallChanged(value)
    }
    @RequiresApi(Build.VERSION_CODES.S)
    private fun watchAudioMode(token:Long): (()->Unit)? {
        val manager=context.getSystemService(AudioManager::class.java) ?: return null
        val listener=AudioManager.OnModeChangedListener{mode->report(token,mode!=AudioManager.MODE_NORMAL)}
        manager.addOnModeChangedListener(ContextCompat.getMainExecutor(context),listener)
        report(token,manager.mode!=AudioManager.MODE_NORMAL)
        return { manager.removeOnModeChangedListener(listener) }
    }
    @Suppress("DEPRECATION")
    private fun watchPhoneState(token:Long): (()->Unit)? {
        val manager=context.getSystemService(TelephonyManager::class.java) ?: return null
        val listener=object:PhoneStateListener() {
            override fun onCallStateChanged(state:Int,phoneNumber:String?) {
                report(token,state!=TelephonyManager.CALL_STATE_IDLE)
            }
        }
        manager.listen(listener,PhoneStateListener.LISTEN_CALL_STATE)
        return {manager.listen(listener,PhoneStateListener.LISTEN_NONE)}
    }
}

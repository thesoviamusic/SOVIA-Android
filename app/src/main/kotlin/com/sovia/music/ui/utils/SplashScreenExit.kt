package com.sovia.music.ui.utils

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.splashscreen.SplashScreen
import com.sovia.music.ui.launch.LaunchGate

fun SplashScreen.handOffToLaunchIntro(introPlays:()->Boolean) {
    setOnExitAnimationListener { provider->
        var finished=false
        fun finish() {
            if(finished) return
            finished=true
            provider.remove()
            LaunchGate.onSplashGone()
        }
        val root=provider.view
        if(root.alpha<=0f) finish() else {
            try {
                ObjectAnimator.ofFloat(root,View.ALPHA,root.alpha,0f).apply {
                    duration=if(introPlays()) 90L else 200L
                    interpolator=PathInterpolator(0.4f,0f,1f,1f)
                    addListener(object:AnimatorListenerAdapter() {
                        override fun onAnimationCancel(animation:Animator)=finish()
                        override fun onAnimationEnd(animation:Animator)=finish()
                    })
                    start()
                }
            } catch(_:Exception) { finish() }
        }
    }
}

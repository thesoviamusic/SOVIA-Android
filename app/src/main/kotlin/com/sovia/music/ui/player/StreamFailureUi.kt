package com.sovia.music.ui.player

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.sovia.music.LocalPlayerConnection
import com.sovia.music.R
import kotlin.math.ceil

val StreamFailureRed=Color(0xFFFF4D4F)
@Composable
fun rememberStreamFailureProgress():State<Float> {
    val connection=LocalPlayerConnection.current
    if(connection==null) return remember{mutableFloatStateOf(-1f)}
    val failure by connection.streamFailure.collectAsState()
    return produceState(-1f,failure) {
        val current=failure
        if(current==null){value=-1f;return@produceState}
        val duration=current.timeoutMs.toDouble()
        if(duration<=0.0){value=1f;return@produceState}
        while(true) {
            val elapsed=SystemClock.elapsedRealtime().toDouble()-current.startedAt
            value=(elapsed/duration).coerceIn(0.0,1.0).toFloat()
            if(value>=1f) break
            withFrameNanos{}
        }
    }
}
@Composable
fun rememberStreamFailureLabel(progress:State<Float>):State<String?> {
    val connection=LocalPlayerConnection.current
    if(connection==null) return remember{mutableStateOf<String?>(null)}
    val failure by connection.streamFailure.collectAsState()
    val context=LocalContext.current
    return remember(failure,progress,context){derivedStateOf {
        val current=failure
        val p=progress.value
        if(current==null||!p.isFinite()||p<0f) null else {
            val seconds=ceil((1.0-p.coerceAtMost(1f))*current.timeoutMs.toDouble()/1000.0)
                .coerceIn(0.0,Int.MAX_VALUE.toDouble()).toInt()
            context.getString(R.string.pc_stream_error_timeout,seconds)
        }
    }}
}
fun Modifier.streamFailureOverlay(progress:State<Float>):Modifier=graphicsLayer {
    compositingStrategy=CompositingStrategy.Offscreen
}.drawWithContent {
    drawContent()
    val p=progress.value
    if(p.isFinite()&&p>0f) {
        val width=size.width*p.coerceAtMost(1f)
        drawRect(StreamFailureRed,topLeft=Offset(size.width-width,0f),size=Size(width,size.height),blendMode=BlendMode.SrcAtop)
    }
}

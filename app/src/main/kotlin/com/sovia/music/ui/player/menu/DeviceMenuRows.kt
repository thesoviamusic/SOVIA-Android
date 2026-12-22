package com.sovia.music.ui.player.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sovia.music.LocalPlayerConnection
import com.sovia.music.R
import com.sovia.music.link.LinkSongs
import com.sovia.music.ui.component.LocalMenuState
import com.sovia.music.ui.component.TopToaster
import com.sovia.music.ui.screens.devices.rememberDevicesLink
import com.sovia.music.ui.screens.devices.showRemoteControl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun DeviceMenuRows(onDismiss:()->Unit) {
    val link=rememberDevicesLink()
    val shown by link.host.menuShown.collectAsState()
    val live by link.host.live.collectAsState()
    val devices by link.host.devices.collectAsState()
    val player=LocalPlayerConnection.current?:return
    val song by player.mediaMetadata.collectAsState()
    val menu=LocalMenuState.current
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    val dismiss by rememberUpdatedState(onDismiss)
    val eligible=remember(devices){devices.filter{it.remoteControl}.associateBy{it.id}}
    val around=remember(live,eligible){link.host.liveDevices().mapNotNull{device->
        eligible[device.id]?.let{device to it}
    }}
    if(!shown) return
    for((device,paired) in around) {
        key(device.id) {
            Spacer(Modifier.height(8.dp))
            MenuRow(icon=R.drawable.cast_connected,title=stringResource(R.string.tv_menu_play_on,device.name),
                onClick={
                    link.remote.start(paired,handOver=false)
                    link.remote.handOver()
                    dismiss()
                })
            Spacer(Modifier.height(8.dp))
            MenuRow(icon=R.drawable.playlist_play,title=stringResource(R.string.tv_menu_play_next_on,device.name),
                enabled=song!=null,onClick={
                    val selected=player.mediaMetadata.value?:return@MenuRow
                    scope.launch {
                        val success=try {
                            link.host.tell(device,"/next",JSONObject().put("songs",LinkSongs.listToJson(listOf(selected))))!=null
                        }catch(e:CancellationException){throw e}catch(_:Exception){false}
                        TopToaster.show(context.getString(if(success) R.string.tv_menu_next_sent else R.string.tv_menu_unreachable,device.name))
                    }
                    dismiss()
                })
            Spacer(Modifier.height(8.dp))
            MenuRow(icon=R.drawable.tune,title=stringResource(R.string.tv_menu_control,device.name),onClick={
                link.remote.start(paired,handOver=false)
                dismiss()
                menu.showRemoteControl(link)
            })
        }
    }
}

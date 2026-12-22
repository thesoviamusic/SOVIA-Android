package com.sovia.music.ui.screens.devices

import androidx.compose.runtime.*
import com.sovia.music.R
import com.sovia.music.link.LinkPeer
import com.sovia.music.link.phone.PairException
import com.sovia.music.link.phone.PhoneLinkHost
import kotlinx.coroutines.CancellationException

sealed interface PairUi {
    data object Idle:PairUi
    data object Working:PairUi
    data object WrongCode:PairUi
    data object Full:PairUi
    data object Failed:PairUi
    data object Outdated:PairUi
    data object NoneFound:PairUi
    data class Done(val name:String):PairUi
}
internal val PairUi.note:Int? get()=when(this) {
    PairUi.Working->R.string.tv_link_pairing
    PairUi.WrongCode->R.string.devices_wrong_code
    PairUi.Full->R.string.devices_pair_full
    PairUi.Failed->R.string.devices_pair_failed
    PairUi.Outdated->R.string.devices_pair_outdated
    PairUi.NoneFound->R.string.devices_enter_code_none
    else->null
}
internal val PairUi.isProblem:Boolean get()=when(this) {
    PairUi.WrongCode,PairUi.Full,PairUi.Failed,PairUi.Outdated,PairUi.NoneFound->true
    else->false
}
@Stable internal class PairAttempt(private val host:PhoneLinkHost) {
    var state by mutableStateOf<PairUi>(PairUi.Idle)
        private set
    private var generation=0L
    fun reset(){generation++;state=PairUi.Idle}
    suspend fun pair(peers:List<LinkPeer>,code:String) {
        if(state==PairUi.Working) return
        if(peers.isEmpty()){state=PairUi.NoneFound;return}
        val token=++generation
        state=PairUi.Working
        val reasons=HashSet<PairException.Reason>()
        try {
            for(peer in peers) {
                if(token!=generation) return
                val result=host.pair(peer,code)
                if(token!=generation) return
                val paired=result.getOrNull()
                if(paired!=null){state=PairUi.Done(paired.name);return}
                val failure=result.exceptionOrNull()
                if(failure is CancellationException) throw failure
                (failure as? PairException)?.reason?.let(reasons::add)
            }
            if(token==generation) state=when {
                PairException.Reason.Full in reasons->PairUi.Full
                PairException.Reason.WrongCode in reasons->PairUi.WrongCode
                PairException.Reason.Outdated in reasons->PairUi.Outdated
                else->PairUi.Failed
            }
        }catch(e:CancellationException){if(token==generation) state=PairUi.Idle;throw e}
        catch(_:Exception){if(token==generation) state=PairUi.Failed}
    }
}

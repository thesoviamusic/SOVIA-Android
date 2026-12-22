package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sovia.music.R
import com.sovia.music.scrobble.ScrobbleSite
import com.sovia.music.scrobble.Scrobbler
import com.sovia.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject

@HiltViewModel
class IntegrationsViewModel @Inject constructor(@ApplicationContext context:Context,private val scrobbler:Scrobbler):ViewModel() {
    val accounts:StateFlow<Map<ScrobbleSite,String>> = context.dataStore.data.map { prefs->
        buildMap {
            for(site in ScrobbleSite.entries) {
                val user=prefs[site.usernameKey]
                if(!user.isNullOrBlank()&&prefs[site.sessionKey]!=null) put(site,user)
            }
        }
    }.distinctUntilChanged().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyMap())
    val pending:StateFlow<Int> = scrobbler.pending
    private val _sendResult=MutableStateFlow<Int?>(null)
    val sendResult:StateFlow<Int?> = _sendResult.asStateFlow()
    private val sendGate=Mutex()
    suspend fun signIn(site:ScrobbleSite,username:String,password:String):String=scrobbler.signIn(site,username,password)
    suspend fun signInWithToken(site:ScrobbleSite,token:String):String=scrobbler.signInWithToken(site,token)
    fun signOut(site:ScrobbleSite){viewModelScope.launch{scrobbler.signOut(site)}}
    fun sendNow() {
        viewModelScope.launch {
            if(!sendGate.tryLock()) return@launch
            try {_sendResult.value=if(scrobbler.send()) R.string.scrobble_all_sent else R.string.scrobble_send_later}
            catch(e:CancellationException){throw e}
            catch(_:Exception){_sendResult.value=R.string.scrobble_send_later}
            finally{sendGate.unlock()}
        }
    }
    fun clearSendResult(){_sendResult.value=null}
}

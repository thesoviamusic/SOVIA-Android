package com.sovia.music.ui.menu

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import com.sovia.music.LocalDatabase
import com.sovia.music.R
import com.sovia.music.db.entities.PlaylistEntity
import com.sovia.music.importer.PlaylistSourceRecord
import com.sovia.music.ui.component.TextFieldDialog
import com.sovia.music.utils.reportException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ImportPlaylistDialog(isVisible:Boolean,onGetSong:suspend ()->List<String>,playlistTitle:String,
    onDismiss:()->Unit,onImportedPlaylist:(String)->Unit={},sourcePlaylistId:String?=null) {
    val database=LocalDatabase.current
    val scope=rememberCoroutineScope()
    val load by rememberUpdatedState(onGetSong)
    val imported by rememberUpdatedState(onImportedPlaylist)
    val dismiss by rememberUpdatedState(onDismiss)
    var busy by remember{mutableStateOf(false)}
    if(!isVisible) return
    val initial=remember(playlistTitle,sourcePlaylistId){TextFieldValue(playlistTitle)}
    TextFieldDialog(icon={Icon(painterResource(R.drawable.add),contentDescription=null)},
        title={Text(stringResource(R.string.import_playlist))},initialTextFieldValue=initial,autoFocus=false,
        onDismiss={if(!busy) dismiss()},onDone={finalName->
            val name=finalName.trim()
            if(!busy&&name.isNotEmpty()) {
                busy=true
                scope.launch {
                    try {
                        val id=withContext(Dispatchers.IO) {
                            val songs=load()
                            val newPlaylist=PlaylistEntity(name=name)
                            database.query{insert(newPlaylist)}
                            val playlist=database.playlist(newPlaylist.id).firstOrNull()?:error("Playlist not saved")
                            database.addSongToPlaylist(playlist,songs)
                            sourcePlaylistId?.let{PlaylistSourceRecord(database).rememberYouTubeCopy(newPlaylist.id,it,songs)}
                            newPlaylist.id
                        }
                        dismiss()
                        imported(id)
                    }catch(e:CancellationException){throw e}catch(e:Exception){reportException(e)}
                    finally{busy=false}
                }
            }
        })
}

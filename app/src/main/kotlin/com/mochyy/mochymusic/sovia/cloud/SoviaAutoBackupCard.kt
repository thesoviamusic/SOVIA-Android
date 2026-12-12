package com.mochyy.mochymusic.sovia.cloud

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.playback.queues.ListQueue
import kotlinx.coroutines.*

/** Runs once per signed-in foreground session. No hidden service, no polling while app is backgrounded. */
@Composable
internal fun SoviaAutoBackupEffect(db: MusicDatabase, player: PlayerConnection?) {
    if(!SoviaHistoryPolicy.enabled) return
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val uid=FirebaseAuth.getInstance().currentUser?.uid ?: return
    val backup=remember(context,db,uid) { SoviaAutomaticBackup(context,db) }
    val latestPlayer by rememberUpdatedState(player)
    LaunchedEffect(lifecycle,uid,db) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while(isActive) {
                val progress = try { SoviaArtworkRepair.run(context,db,uid) }
                    catch(e:CancellationException) { throw e }
                    catch(_:Exception) { null }
                delay(if(progress?.more == true) 90_000L else 15 * 60 * 1000L)
            }
        }
    }
    LaunchedEffect(lifecycle,uid,backup) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while(isActive) {
                if(backup.active(uid)) {
                    try { backup.sync(uid,latestPlayer) }
                    catch(e:CancellationException) { throw e }
                    catch(e:Exception) { /* network failure leaves the previous cloud backup intact */ }
                }
                delay(15 * 60 * 1000L)
            }
        }
    }
}

@Composable
internal fun SoviaAutoBackupCard() {
    val context=LocalContext.current
    val db=LocalDatabase.current
    val player=LocalPlayerConnection.current
    val auth=remember { FirebaseAuth.getInstance() }
    val user=auth.currentUser ?: return
    val uid=user.uid
    val backup=remember(context,db,uid) { SoviaAutomaticBackup(context,db) }
    val scope=rememberCoroutineScope()
    var selected by remember(uid) { mutableStateOf<String?>(null) }
    var busy by remember(uid) { mutableStateOf(false) }
    var enabled by remember(uid) { mutableStateOf(backup.active(uid)) }
    var status by remember(uid) { mutableStateOf(backup.status(uid)) }
    var result by remember(uid) { mutableStateOf("") }
    var point by remember(uid) { mutableStateOf<SoviaAutomaticBackup.Resume?>(null) }
    LaunchedEffect(uid) {
        while(isActive) {
            enabled=backup.active(uid);status=backup.status(uid)
            if(SoviaHistoryPolicy.enabled) point=try { backup.resumePoint() } catch(e:CancellationException) { throw e } catch(e:Exception) { null }
            delay(2500)
        }
    }
    Card(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=10.dp)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("SOVIA Account & Cloud",style=MaterialTheme.typography.titleMedium)
            Text(user.displayName.orEmpty().ifBlank { "SOVIA account" });user.email?.let { Text(it) }
            Text(if(SoviaHistoryPolicy.enabled) "Account backup: $status" else "Cloud release locked until production security verification.")
            if(SoviaHistoryPolicy.enabled) {
                Text("Online history, supported likes/playlists, selected appearance and last online track position. Profile photos stay on this device. Compressed backup, one active device; restore on an empty device. No audio or credentials.")
                if(enabled) {
                    Button(enabled=!busy,onClick={selected="sync"}) { Text("Back up now") }
                    OutlinedButton(enabled=!busy,onClick={selected="pause"}) { Text("Pause automatic backup") }
                } else {
                    Button(enabled=!busy,onClick={selected="start"}) { Text("Create account backup") }
                    OutlinedButton(enabled=!busy,onClick={selected="restore"}) { Text("Restore & enable backup") }
                    TextButton(enabled=!busy,onClick={selected="resume"}) { Text("Resume previous backup") }
                }
                TextButton(enabled=!busy,onClick={
                    busy=true;result=""
                    scope.launch {
                        try {
                            val progress=SoviaArtworkRepair.run(context,db,uid)
                            result="Recovered ${progress.fixed} artwork entries from the original catalog. Missing entries retry automatically."
                        } catch(e:CancellationException) { throw e }
                        catch(e:Exception) { result="Catalog repair unavailable. Check connection and account." }
                        finally { busy=false }
                    }
                }) { Text("Refresh missing catalog artwork") }
                TextButton(enabled=!busy,onClick={selected="delete"}) { Text("Delete cloud backup") }
                val resume=point
                if(resume!=null&&player!=null) OutlinedButton(enabled=!busy,onClick={
                    scope.launch {
                        try {
                            val song=db.getSongById(resume.id)
                            check(auth.currentUser?.uid==uid && song!=null && !song.song.isLocal && !song.song.isUploaded && song.song.localUri.isNullOrBlank())
                            player.playQueue(ListQueue(items=listOf(song.toMediaItem()),position=resume.position))
                        } catch(e:CancellationException) { throw e }
                        catch(e:Exception) { result="Could not resume this track." }
                    }
                }) { Text("Continue last restored track") }
            }
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(result.isNotBlank()) Text(result)
            OutlinedButton(enabled=!busy,onClick={selected="logout"}) { Text("Sign out") }
        }
    }
    val action=selected
    if(action!=null) AlertDialog(onDismissRequest={selected=null},title={Text("Confirm account action")},text={Text(when(action) {
        "start" -> "Confirm this device's existing local library is yours. This binds it to your current account and backs up supported music metadata, listening history, selected appearance and last playback position. Profile photos stay on this device. Automatic backup runs while the app is open. A previous active cloud backup will not be replaced."
        "restore" -> "Restore your account's latest backup into an empty music library and make this device the new automatic backup writer. Saved appearance replaces corresponding settings. Your local profile picture stays unchanged."
        "resume" -> "Resume this device's previous automatic backup only if no newer revision exists."
        "sync" -> "Save the current supported data to your account. Deleted local entries are omitted from the next snapshot."
        "delete" -> "Erase the saved account backup, including history and playback position. Local data stays intact. Other devices with stale revisions cannot silently restore the deleted cloud snapshot."
        "pause" -> "Stop automatic backup on this device. Existing cloud and local data stay intact."
        else -> "Sign out. Local data stays on this device."
    })},confirmButton={TextButton(onClick={
        selected=null;busy=true;result=""
        scope.launch {
            try {
                when(action) {
                    "start" -> backup.start(uid,player)
                    "restore" -> {
                        backup.restore(uid)
                        // Cloud restore has already committed. Catalog repair is local and independent.
                        try { SoviaArtworkRepair.run(context,db,uid) }
                        catch(e:CancellationException) { throw e }
                        catch(_:Exception) { }
                    }
                    "resume" -> backup.resumeBackup(uid)
                    "sync" -> backup.sync(uid,player)
                    "pause" -> backup.disable(uid)
                    "delete" -> backup.deleteBackup(uid)
                    "logout" -> { if(auth.currentUser?.uid==uid) auth.signOut() }
                }
                enabled=backup.active(uid);status=backup.status(uid);result=status
            } catch(e:CancellationException) { throw e }
            catch(e:Exception) { result=e.message?.takeIf { e is IllegalStateException && it.length<=180 } ?: "Cloud action failed. Check connection, account ownership and backup limits." }
            finally { busy=false }
        }
    }){Text("Confirm")}},dismissButton={TextButton(onClick={selected=null}){Text("Cancel")}})
}

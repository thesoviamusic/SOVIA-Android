package com.mochyy.mochymusic.sovia.cloud

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.CircleShape
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.component.SettingsItem
import com.mochyy.mochymusic.ui.component.AppSwitch
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.ui.screens.settings.SettingsSection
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
internal fun SoviaAccountCloudScreen(navController: NavController) {
    SubSettingsScaffold(
        title = stringResource(R.string.sovia_account_cloud_title),
        onBack = { navController.navigateUp() },
    ) {
        SoviaAutoBackupCard()
    }
}

@Composable
internal fun SoviaAutoBackupCard() {
    val context=LocalContext.current
    val db=LocalDatabase.current
    val player=LocalPlayerConnection.current
    val auth=remember { FirebaseAuth.getInstance() }
    var signedInUser by remember(auth) { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { signedInUser = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val user=signedInUser
    if (user == null) {
        SettingsSection(null, listOf(SettingsItem(
            title = { Text("Signed out") },
            descriptionText = "Sign in to manage your account backup.",
            icon = painterResource(R.drawable.person),
            iconShape = CircleShape,
        )))
        return
    }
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
    val cloudIcon = painterResource(R.drawable.cloud)
    val personIcon = painterResource(R.drawable.person)
    val infoIcon = painterResource(R.drawable.info)
    fun actionRow(title: String, description: String? = null, run: () -> Unit): SettingsItem =
        SettingsItem(title = { Text(title) }, descriptionText = description,
            icon = cloudIcon, iconShape = CircleShape, enabled = !busy, onClick = run)

    SettingsSection("Account", listOf(
        SettingsItem(title = { Text(user.displayName.orEmpty().ifBlank { "SOVIA account" }) },
            description = { user.email?.let { Text(it) } }, icon = personIcon, iconShape = CircleShape),
        actionRow("Sign out") { selected = "logout" },
    ))
    SettingsSection("Cloud backup", listOf(
        SettingsItem(title = { Text(if (SoviaHistoryPolicy.enabled) "Backup status" else "Cloud unavailable") },
            description = { Text(if (SoviaHistoryPolicy.enabled) status else "Pending security verification") },
            icon = cloudIcon, iconShape = CircleShape),
    ))
    if (SoviaHistoryPolicy.enabled) {
        val rows = mutableListOf<SettingsItem>()
        rows += SettingsItem(
            title = { Text("Automatic backup") },
            descriptionText = "While the app is open",
            icon = cloudIcon, iconShape = CircleShape, enabled = !busy,
            onClick = { selected = if (enabled) "pause" else "start" },
            trailingContent = {
                AppSwitch(checked = enabled, enabled = !busy,
                    onCheckedChange = { selected = if (it) "start" else "pause" })
            },
        )
        if (enabled) {
            rows += actionRow("Back up now") { selected = "sync" }
        } else {
            rows += actionRow("Create account backup") { selected = "start" }
            rows += actionRow("Restore & enable backup", "Requires an empty music library") { selected = "restore" }
            rows += actionRow("Resume previous backup") { selected = "resume" }
        }
        rows += actionRow("Refresh missing artwork") {
                    busy=true;result=""
                    scope.launch {
                        try {
                            val progress=SoviaArtworkRepair.run(context,db,uid)
                            result="Recovered ${progress.fixed} artwork entries from the original catalog. Missing entries retry automatically."
                        } catch(e:CancellationException) { throw e }
                        catch(e:Exception) { result="Catalog repair unavailable. Check connection and account." }
                        finally { busy=false }
                    }

        }
        val resume = point
        if (resume != null && player != null) {
            rows += actionRow("Continue last restored track") {
                    scope.launch {
                        try {
                            val song=db.getSongById(resume.id)
                            check(auth.currentUser?.uid==uid && song!=null && !song.song.isLocal && !song.song.isUploaded && song.song.localUri.isNullOrBlank())
                            player.playQueue(ListQueue(items=listOf(song.toMediaItem()),position=resume.position))
                        } catch(e:CancellationException) { throw e }
                        catch(e:Exception) { result="Could not resume this track." }
                    }

            }
        }
        SettingsSection("Backup controls", rows)
        SettingsSection("Manage data", listOf(actionRow("Delete cloud backup") { selected = "delete" }))
    }
    SettingsSection("Privacy", listOf(
        SettingsItem(title = { Text("What is backed up") },
            description = { Text("Supported library, history, appearance and last online track position.") },
            icon = infoIcon, iconShape = CircleShape),
        SettingsItem(title = { Text("Stored on this device") },
            description = { Text("Profile photos, audio and credentials are not included in cloud backups.") },
            icon = infoIcon, iconShape = CircleShape),
        SettingsItem(title = { Text("One active backup device") },
            description = { Text("Restore into an empty library. Your local data is not deleted by deleting a cloud backup.") },
            icon = infoIcon, iconShape = CircleShape),
    ))
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (result.isNotBlank()) Text(result, modifier = Modifier.padding(vertical = 8.dp))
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

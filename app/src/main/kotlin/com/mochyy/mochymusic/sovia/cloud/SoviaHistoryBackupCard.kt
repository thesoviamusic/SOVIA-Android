package com.mochyy.mochymusic.sovia.cloud

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.LocalDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Preview card until the deployment/security checkpoint is complete. */
@Composable
internal fun SoviaHistoryBackupCard() {
    val database = LocalDatabase.current
    val scope = rememberCoroutineScope()
    var action by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SOVIA Cloud History", style = MaterialTheme.typography.titleMedium)
            Text(if (SoviaHistoryPolicy.enabled) "Save or restore listening history using your SOVIA account."
                else "Cloud history is disabled pending security verification. Your listening history remains on this device.")
            if (SoviaHistoryPolicy.enabled) {
                Text("Only online-track history is included. Backups do not automatically erase deleted history.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { action = "backup" }, enabled = !busy) { Text("Back up") }
                    OutlinedButton(onClick = { action = "restore" }, enabled = !busy) { Text("Restore") }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (status.isNotBlank()) Text(status)
        }
    }
    val selected = action
    if (selected != null) {
        AlertDialog(onDismissRequest = { action = null }, title = { Text("Confirm account ownership") },
            text = { Text(if (selected == "backup")
                "Confirm that all existing listening history in this local library is yours. This permanently associates this library with your current SOVIA account and uploads online track identifiers, titles, primary artist, album and listening times. You cannot switch the bound library to another account."
                else "Confirm this local library belongs to your current SOVIA account. Restore adds missing cloud history without erasing local history; previously deleted entries may return.") },
            confirmButton = { TextButton(onClick = {
                action = null
                busy = true
                scope.launch {
                    try {
                        val backup = SoviaHistoryBackup(database)
                        backup.bind()
                        val (count, skipped) = if (selected == "backup") backup.backup() else backup.restore()
                        status = if (selected == "backup") "Backed up $count new events; $skipped skipped."
                            else "Restored $count events; $skipped skipped."
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { status = "Cloud operation stopped. Check your account, network and setup, then retry." }
                    finally { busy = false }
                }
            }) { Text("Confirm") } }, dismissButton = { TextButton(onClick = { action = null }) { Text("Cancel") } })
    }
}

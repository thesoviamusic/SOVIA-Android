package com.mochyy.mochymusic.sovia.cloud

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.LocalDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun SoviaLibraryCloudCard() {
    val db = LocalDatabase.current
    val scope = rememberCoroutineScope()
    var action by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=10.dp)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("SOVIA Library Backup",style=MaterialTheme.typography.titleMedium)
            Text(if (SoviaHistoryPolicy.enabled) "Save online liked tracks and supported locally-created playlists. Restore merges missing data."
                else "Cloud library backup is disabled until security verification is complete.")
            if (SoviaHistoryPolicy.enabled) {
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(enabled=!busy,onClick={action="backup"}) { Text("Save") }
                    OutlinedButton(enabled=!busy,onClick={action="restore"}) { Text("Restore") }
                }
                TextButton(enabled=!busy,onClick={action="delete"}) { Text("Delete cloud library backup") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (status.isNotBlank()) Text(status)
        }
    }
    val selected=action
    if (selected!=null) AlertDialog(onDismissRequest={action=null},title={Text("Confirm cloud library action")},
        text={Text(when(selected) {
            "backup" -> "Replace the account's library snapshot with this device's supported online likes and playlists. Bind your library in Cloud History first. Local files, remote playlists and large libraries are not included."
            "restore" -> "Add missing likes and playlists. Existing playlists are kept. Previously unliked tracks may return."
            else -> "Delete only the saved library snapshot. Listening history, appearance and local data remain unchanged."
        })},confirmButton={TextButton(onClick={
            action=null; busy=true
            scope.launch {
                try {
                    val backup=SoviaLibraryBackup(db)
                    status=when(selected){"backup"->backup.backup();"restore"->backup.restore();else->backup.deleteSnapshot()}
                } catch(e:CancellationException){throw e}
                catch(e:Exception){status="Operation stopped. Check account ownership, connection and snapshot limits."}
                finally{busy=false}
            }
        }){Text("Confirm")}},dismissButton={TextButton(onClick={action=null}){Text("Cancel")}})
}

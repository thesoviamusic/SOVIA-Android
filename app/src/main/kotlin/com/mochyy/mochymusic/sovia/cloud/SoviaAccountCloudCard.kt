package com.mochyy.mochymusic.sovia.cloud

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.mochyy.mochymusic.LocalDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun SoviaAccountCloudCard() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = LocalDatabase.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val uid = user?.uid
    var pending by remember(uid) { mutableStateOf<String?>(null) }
    var busy by remember(uid) { mutableStateOf(false) }
    var status by remember(uid) { mutableStateOf("") }
    var ownerStatus by remember(uid) { mutableStateOf("Checking local library…") }
    LaunchedEffect(uid) {
        ownerStatus = try {
            val owner = db.soviaCloudOwner()
            when {
                owner == null -> "Local library not bound yet"
                owner.uid == uid -> "Local library belongs to this account"
                else -> "Local library belongs to another account"
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { "Could not check local library" }
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SOVIA Account", style = MaterialTheme.typography.titleMedium)
            Text(user?.displayName.orEmpty().ifBlank { "Signed-in account" })
            user?.email?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(ownerStatus, style = MaterialTheme.typography.bodySmall)
            Text("Appearance backup", style = MaterialTheme.typography.titleSmall)
            Text(if (SoviaHistoryPolicy.enabled) "Save selected theme, home and player preferences. Does not include account credentials or local files."
                else "Cloud backup is unavailable until security verification is complete.")
            if (SoviaHistoryPolicy.enabled && uid != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = { pending = "backup" }) { Text("Save") }
                    OutlinedButton(enabled = !busy, onClick = { pending = "restore" }) { Text("Restore") }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (status.isNotBlank()) Text(status)
            if (uid != null) OutlinedButton(enabled = !busy, onClick = { pending = "logout" }) { Text("Sign out") }
        }
    }
    val action = pending
    if (action != null) AlertDialog(
        onDismissRequest = { pending = null },
        title = { Text(when (action) { "logout" -> "Sign out?"; "backup" -> "Replace cloud appearance backup?"; else -> "Restore appearance?" }) },
        text = { Text(when (action) {
            "logout" -> "Local music data stays on this device. If the library is bound to this account, sign in with the same account to access it again."
            "backup" -> "This replaces the saved appearance snapshot for your account. Bind your library in Cloud History first."
            else -> "Saved appearance settings will overwrite corresponding local settings. Other settings stay unchanged."
        }) },
        confirmButton = { TextButton(onClick = {
            pending = null
            if (action == "logout") { if (auth.currentUser?.uid == uid) auth.signOut() }
            else {
                busy = true
                scope.launch {
                    try {
                        val backup = SoviaAppearanceBackup(context, db)
                        val n = if (action == "backup") backup.backup() else backup.restore()
                        status = if (action == "backup") "Saved $n preferences." else "Restored $n preferences."
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { status = "Operation failed. Check your account binding and connection." }
                    finally { busy = false }
                }
            }
        }) { Text("Confirm") } },
        dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } }
    )
}

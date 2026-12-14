package com.sovia.music.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.sovia.music.BuildConfig
import com.sovia.music.R
import com.sovia.music.ui.component.SettingsItem
import com.sovia.music.ui.component.SubSettingsScaffold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val SoviaReportRoute = "sovia_report_problem"

@Composable
fun SoviaReportScreen(navController: NavController) {
    val auth = remember { FirebaseAuth.getInstance() }
    val user = auth.currentUser
    val scope = rememberCoroutineScope()
    var category by rememberSaveable { mutableStateOf("Playback") }
    var message by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("") }
    var sent by rememberSaveable { mutableStateOf(false) }
    val categories = listOf("Playback", "Wrong artwork", "Missing song", "App bug", "Account / cloud", "Other")
    SubSettingsScaffold(title = "Report a problem", onBack = { navController.navigateUp() }) {
        Text("Tell SOVIA what went wrong. Reports are private to the support team. Do not include passwords, payment details, or other sensitive information.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        val marker = painterResource(R.drawable.info)
        SettingsSection("Category", categories.map { option ->
            SettingsItem(title = { Text(option) }, icon = marker, enabled = !busy && !sent,
                trailingContent = { RadioButton(selected = category == option, onClick = null) },
                onClick = { if (!busy && !sent) category = option })
        })
        OutlinedTextField(value = message, onValueChange = { message = it.take(2000) },
            modifier = Modifier.fillMaxWidth(), enabled = !busy && !sent,
            label = { Text("Describe the problem") }, minLines = 4, maxLines = 8,
            supportingText = { Text("${message.length}/2000") })
        Spacer(Modifier.height(12.dp))
        Text("One pending report per account. Submit again after support has reviewed the previous report.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        Button(modifier = Modifier.fillMaxWidth(), enabled = user != null && !busy && !sent && message.trim().length >= 10,
            onClick = {
                val uid = auth.currentUser?.uid ?: return@Button
                if (uid != user?.uid) return@Button
                busy = true
                status = ""
                val data = mapOf("category" to category, "message" to message.trim(),
                    "versionCode" to BuildConfig.VERSION_CODE, "versionName" to BuildConfig.VERSION_NAME,
                    "createdAt" to FieldValue.serverTimestamp())
                scope.launch {
                    try {
                        suspendCancellableCoroutine<Unit> { continuation ->
                            FirebaseFirestore.getInstance().collection("soviaReports").document(uid).set(data)
                                .addOnCompleteListener { task ->
                                    if (continuation.isActive) {
                                        if (task.isSuccessful) continuation.resume(Unit)
                                        else continuation.resumeWithException(task.exception ?: IllegalStateException("Report not sent"))
                                    }
                                }
                        }
                        sent = true
                        status = "Report submitted. Thank you."
                        message = ""
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { status = "Report not confirmed. Check your connection, sign-in, or whether you already have a pending report." }
                    finally { busy = false }
                }
            }) { Text(if (busy) "Submitting…" else if (sent) "Submitted" else "Submit report") }
        if (user == null) Text("Sign in to submit a report.")
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status.isNotBlank()) Text(status, modifier = Modifier.padding(top = 12.dp))
    }
}

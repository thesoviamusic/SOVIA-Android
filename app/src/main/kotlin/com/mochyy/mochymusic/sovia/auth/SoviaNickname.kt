package com.mochyy.mochymusic.sovia.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest

object SoviaNickname {
    var name by mutableStateOf("")
}

@Composable
fun SoviaNicknameEditor(required: Boolean, onDismiss: () -> Unit = {}) {
    val auth = remember { FirebaseAuth.getInstance() }
    val user = auth.currentUser
    var value by remember(user?.uid, required) {
        mutableStateOf(SoviaNickname.name.ifBlank { user?.displayName.orEmpty() })
    }
    var saving by remember(user?.uid) { mutableStateOf(false) }
    var error by remember(user?.uid) { mutableStateOf<String?>(null) }
    val clean = value.trim()
    val valid = clean.length in 1..30 && clean.none { Character.isISOControl(it) }

    fun save() {
        if (!valid || saving) return
        val current = auth.currentUser
        if (current == null || current.uid != user?.uid) {
            error = "Please sign in again."
            return
        }
        saving = true
        error = null
        val request = UserProfileChangeRequest.Builder().setDisplayName(clean).build()
        current.updateProfile(request).addOnCompleteListener { result ->
            saving = false
            if (result.isSuccessful && auth.currentUser?.uid == current.uid) {
                SoviaNickname.name = clean
                onDismiss()
            } else {
                error = result.exception?.localizedMessage ?: "Couldn't save your name. Try again."
            }
        }
    }

    val page: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxSize().background(Color(0xFF050505))
                .imePadding().padding(horizontal = 28.dp, vertical = 28.dp),
        ) {
            Text("SOVIA", color = Color(0xFF0091FF), fontSize = 14.sp,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(0.9f))
            Text(if (required) "Make it yours." else "Your name.",
                color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.SemiBold,
                lineHeight = 42.sp)
            Spacer(Modifier.height(12.dp))
            Text("What should we call you?", color = Color(0xFFB4B4B8), fontSize = 16.sp)
            Spacer(Modifier.height(30.dp))
            OutlinedTextField(
                value = value,
                onValueChange = { next ->
                    if (next.length <= 30 && next.none { Character.isISOControl(it) }) {
                        value = next
                        error = null
                    }
                },
                singleLine = true,
                placeholder = { Text("Your nickname", color = Color(0xFF77777F)) },
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 20.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                enabled = !saving,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF0091FF),
                    unfocusedBorderColor = Color(0xFF39393D),
                    focusedContainerColor = Color(0xFF141416),
                    unfocusedContainerColor = Color(0xFF141416),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Text("Good evening, ${clean.ifBlank { "Listener" }}",
                color = Color(0xFFAAAAAE), fontSize = 14.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (error != null) {
                Spacer(Modifier.height(12.dp))
                Text(error.orEmpty(), color = Color(0xFFFF8B95), fontSize = 13.sp)
            }
            Spacer(Modifier.weight(1.1f))
            Button(
                onClick = { save() },
                enabled = valid && !saving,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0091FF)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                if (saving) CircularProgressIndicator(
                    modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp
                ) else Text("Continue", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            if (required) {
                TextButton(enabled = !saving, onClick = { auth.signOut() },
                    modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Use another account", color = Color.White)
                }
            }
            if (!required) {
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Cancel", color = Color(0xFFB4B4B8))
                }
            }
        }
    }
    if (required) {
        page()
    } else {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { if (!saving) onDismiss() },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) { Box(Modifier.fillMaxSize()) { page() } }
    }
}

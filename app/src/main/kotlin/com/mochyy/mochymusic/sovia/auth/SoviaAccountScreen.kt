package com.mochyy.mochymusic.sovia.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mochyy.mochymusic.R
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser

@Composable
fun SoviaAuthGate(database: com.mochyy.mochymusic.db.MusicDatabase, onSignedOut: () -> Unit, content: @Composable (String) -> Unit) {
    val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
    if (auth == null) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Box(Modifier.fillMaxSize().background(Color(0xFF080808)), contentAlignment = Alignment.Center) {
                Text("SOVIA account service is not configured. Please install a verified build.",
                    color = Color.White, modifier = Modifier.padding(24.dp))
            }
        }
        return
    }
    var user by remember(auth) { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val signedIn = user
    if (signedIn == null) {
        LaunchedEffect(Unit) { SoviaNickname.name = ""; onSignedOut() }
        MaterialTheme(colorScheme = darkColorScheme()) { SoviaAccountScreen(auth) }
    } else {
        key(signedIn.uid) {
            var ready by remember { mutableStateOf(false) }
            var ownerError by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(signedIn.uid) {
                try {
                    val owner = database.soviaCloudOwner()
                    if (owner != null && owner.uid != signedIn.uid) {
                        onSignedOut()
                        ownerError = "This local library belongs to a different SOVIA account. Sign in with its original account."
                    } else {
                        SoviaNickname.name = signedIn.displayName?.trim().orEmpty()
                        ready = true
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onSignedOut()
                    ownerError = "Could not verify the local library. Restart the app to retry."
                }
            }
            if (ownerError != null) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Column(Modifier.fillMaxSize().background(Color(0xFF080808)).padding(24.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ownerError.orEmpty(), color = Color.White)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { auth.signOut() }) { Text("Sign out") }
                    }
                }
            } else if (!ready) {
                Box(Modifier.fillMaxSize().background(Color(0xFF080808)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            } else if (SoviaNickname.name.isBlank()) {
                MaterialTheme(colorScheme = darkColorScheme()) { SoviaNicknameEditor(required = true) }
            } else {
                content(SoviaNickname.name)
            }
        }
    }
}

@Composable
private fun SoviaAccountScreen(auth: FirebaseAuth) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignup by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    var showWelcome by remember { mutableStateOf(true) }

    androidx.activity.compose.BackHandler(
        enabled = !showWelcome && !loading
    ) {
        password = ""
        message = null
        showWelcome = true
    }

    if (showWelcome) {
        SoviaWelcomeScreen(
            auth = auth,
            loading = loading,
            message = message,
            onLoadingChange = { loading = it },
            onMessage = { message = it },
            onEmail = {
                isSignup = true
                message = null
                showWelcome = false
            },
            onSignIn = {
                isSignup = false
                message = null
                showWelcome = false
            }
        )
        return
    }


    fun errorText(error: Exception?): String = when (
        (error as? FirebaseAuthException)?.errorCode
    ) {
        "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "This email already has an account. Sign in instead."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
            "Invalid email or password."
        "ERROR_USER_NOT_FOUND" -> "Invalid email or password."
        "ERROR_WEAK_PASSWORD" -> "Choose a stronger password."
        "ERROR_NETWORK_REQUEST_FAILED" -> "Check your internet connection."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Try again later."
        else -> "Authentication failed. Try again."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080808))
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top
    ) {
        TextButton(
            enabled = !loading,
            onClick = {
                password = ""
                message = null
                showWelcome = true
            }
        ) {
            Text("‹ Back", color = Color.White)
        }

        Spacer(Modifier.height(24.dp))

        Image(
            painter = painterResource(R.drawable.sovia_brand_logo),
            contentDescription = "SOVIA",
            modifier = Modifier.size(72.dp)
        )

        Spacer(Modifier.height(30.dp))

        Text(
            text = if (isSignup)
                "Create your\\naccount."
            else
                "Welcome\\nback.",
            color = Color.White,
            fontSize = 36.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(12.dp))

        Text(
            if (isSignup)
                "Your music. Your world."
            else
                "Continue your listening journey.",
            color = Color(0xFFA5A5AD),
            fontSize = 15.sp
        )

        Spacer(Modifier.height(30.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White,
                unfocusedBorderColor = Color(0xFF39393D),
                focusedLabelColor = Color.White,
                unfocusedLabelColor = Color(0xFFA5A5AD),
                focusedContainerColor = Color(0xFF151517),
                unfocusedContainerColor = Color(0xFF151517)
            ),
            singleLine = true,
            enabled = !loading,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White,
                unfocusedBorderColor = Color(0xFF39393D),
                focusedLabelColor = Color.White,
                unfocusedLabelColor = Color(0xFFA5A5AD),
                focusedContainerColor = Color(0xFF151517),
                unfocusedContainerColor = Color(0xFF151517)
            ),
            singleLine = true,
            enabled = !loading,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                val cleanEmail = email.trim()

                message = when {
                    cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS
                        .matcher(cleanEmail).matches() ->
                        "Enter a valid email address."
                    password.isBlank() ->
                        "Enter your password."
                    isSignup && password.length < 6 ->
                        "Password must contain at least 6 characters."
                    else -> null
                }

                if (message == null && !loading) {
                    loading = true

                    val task = if (isSignup) {
                        auth.createUserWithEmailAndPassword(
                            cleanEmail,
                            password
                        )
                    } else {
                        auth.signInWithEmailAndPassword(
                            cleanEmail,
                            password
                        )
                    }

                    task.addOnCompleteListener { result ->
                        loading = false
                        if (!result.isSuccessful) {
                            message = errorText(result.exception)
                        }
                    }
                }
            },
            enabled = !loading,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black
            ),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(if (isSignup) "Create account" else "Sign in")
            }
        }

        Spacer(Modifier.height(12.dp))

        SoviaGoogleSignInButton(
            auth = auth,
            enabled = !loading,
            onLoadingChange = { loading = it },
            onMessage = { message = it }
        )

        if (!isSignup) {
            TextButton(
                enabled = !loading,
                onClick = {
                    val cleanEmail = email.trim()
                    if (!android.util.Patterns.EMAIL_ADDRESS
                            .matcher(cleanEmail).matches()
                    ) {
                        message = "Enter your email first."
                    } else {
                        loading = true
                        auth.sendPasswordResetEmail(cleanEmail)
                            .addOnCompleteListener { result ->
                                loading = false
                                message = "If an account exists, check your email for reset instructions."
                            }
                    }
                }
            ) {
                Text("Forgot password?")
            }
        }

        TextButton(
            enabled = !loading,
            onClick = {
                isSignup = !isSignup
                message = null
                password = ""
            }
        ) {
            Text(
                if (isSignup) "Already have an account? Sign in"
                else "New to SOVIA? Create account"
            )
        }

        message?.let {
            Spacer(Modifier.height(12.dp))
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

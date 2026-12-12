package com.mochyy.mochymusic.sovia.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.mochyy.mochymusic.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SoviaGoogleSignInButton(
    auth: FirebaseAuth,
    enabled: Boolean,
    onLoadingChange: (Boolean) -> Unit,
    onMessage: (String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) {
        CredentialManager.create(context)
    }

    OutlinedButton(
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color(0xFF29292D)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0xFF151517),
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(20.dp),
        onClick = {
            onLoadingChange(true)
            onMessage(null)

            scope.launch {
                try {
                    val option = GetGoogleIdOption.Builder()
                        .setServerClientId(
                            context.getString(R.string.default_web_client_id)
                        )
                        .setFilterByAuthorizedAccounts(false)
                        .setAutoSelectEnabled(false)
                        .build()

                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(option)
                        .build()

                    val result = manager.getCredential(
                        context = context,
                        request = request
                    )

                    val credential = result.credential

                    if (
                        credential !is CustomCredential ||
                        credential.type !=
                        GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                    ) {
                        onMessage("Unsupported Google credential.")
                        onLoadingChange(false)
                        return@launch
                    }

                    val googleToken =
                        GoogleIdTokenCredential.createFrom(credential.data)

                    val firebaseCredential =
                        GoogleAuthProvider.getCredential(
                            googleToken.idToken,
                            null
                        )

                    auth.signInWithCredential(firebaseCredential)
                        .addOnCompleteListener { task ->
                            onLoadingChange(false)

                            if (!task.isSuccessful) {
                                onMessage(
                                    task.exception?.localizedMessage
                                        ?: "Google sign-in failed."
                                )
                            }
                        }
                } catch (_: GetCredentialCancellationException) {
                    onLoadingChange(false)
                } catch (e: CancellationException) {
                    onLoadingChange(false)
                    throw e
                } catch (e: Exception) {
                    onLoadingChange(false)
                    onMessage(
                        when {
                            e.message?.contains(
                                "network",
                                ignoreCase = true
                            ) == true -> "Check your internet connection."

                            else -> "Google sign-in unavailable. Please try again."
                        }
                    )
                }
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "G",
                color = Color(0xFF4285F4),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.width(18.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    "Continue with Google",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    "Use your Google account",
                    color = Color(0xFFA5A5AD),
                    fontSize = 13.sp
                )
            }

            Text(
                "›",
                color = Color(0xFFA5A5AD),
                fontSize = 26.sp
            )
        }
    }
}

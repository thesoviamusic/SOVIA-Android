package com.mochyy.mochymusic.sovia.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.mochyy.mochymusic.R

@Composable
internal fun SoviaWelcomeScreen(
    auth: FirebaseAuth,
    loading: Boolean,
    message: String?,
    onLoadingChange: (Boolean) -> Unit,
    onMessage: (String?) -> Unit,
    onEmail: () -> Unit,
    onSignIn: () -> Unit
) {
    val muted = Color(0xFFA5A5AD)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080808))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 26.dp, vertical = 24.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.sovia_brand_logo),
            contentDescription = "SOVIA",
            modifier = Modifier.size(76.dp)
        )

        Spacer(Modifier.height(44.dp))

        Text(
            text = "Welcome to\nSOVIA.",
            color = Color.White,
            fontSize = 38.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Closer to the music.",
            color = muted,
            fontSize = 16.sp
        )

        Spacer(Modifier.height(38.dp))

        Text(
            text = "GET STARTED",
            color = muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp
        )

        Spacer(Modifier.height(14.dp))

        val shape = RoundedCornerShape(22.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF151517), shape)
                .border(1.dp, Color(0xFF29292D), shape)
                .clickable(enabled = !loading, onClick = onEmail)
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "\u2709",
                color = Color.White,
                fontSize = 28.sp
            )

            Spacer(Modifier.width(18.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    "Continue with Email",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "Create your SOVIA account",
                    color = muted,
                    fontSize = 13.sp
                )
            }

            Text("›", color = muted, fontSize = 26.sp)
        }

        Spacer(Modifier.height(14.dp))

        SoviaGoogleSignInButton(
            auth = auth,
            enabled = !loading,
            onLoadingChange = onLoadingChange,
            onMessage = onMessage
        )

        if (loading) {
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator(
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.CenterHorizontally),
                color = Color.White,
                strokeWidth = 2.dp
            )
        }

        message?.let {
            Spacer(Modifier.height(16.dp))
            Text(it, color = Color(0xFFFF929C), fontSize = 14.sp)
        }

        Spacer(Modifier.height(28.dp))

        TextButton(
            enabled = !loading,
            onClick = onSignIn,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(
                "Already have an account? Sign in",
                color = Color.White
            )
        }
    }
}

package com.cassie.oneday.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.R
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.signInFailed
import com.cassie.oneday.i18n.signInWithGoogle
import kotlinx.coroutines.launch

// iOS ProviderCapsuleLabel (SignInView.swift): every provider is the same white capsule with a
// hairline black border, so Google and email read as equal choices.
@Composable
private fun ProviderCapsule(title: String, height: Dp, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(height).clip(CircleShape).background(Color.White)
            .border(BorderStroke(1.dp, Color.Black.copy(alpha = 0.15f)), CircleShape).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Text(title, color = Color.Black, fontSize = (height.value * 0.38f).sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun GoogleCapsuleButton(height: Dp, onSignedIn: () -> Unit, onError: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    ProviderCapsule(Strings.signInWithGoogle, height, onClick = {
        if (working) return@ProviderCapsule
        working = true
        scope.launch {
            when (val outcome = requestGoogleSignIn(context)) {
                is GoogleSignInOutcome.Success -> {
                    val account = OneDayApp.instance.account
                    if (account.displayName.value.isEmpty() && !outcome.displayName.isNullOrBlank()) {
                        account.setDisplayName(outcome.displayName)
                    }
                    onSignedIn()
                }
                GoogleSignInOutcome.Cancelled -> Unit
                GoogleSignInOutcome.Failed -> onError(Strings.signInFailed)
            }
            working = false
        }
    }) {
        if (working) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
        } else {
            Image(painterResource(R.drawable.google_g), null, Modifier.size(18.dp))
        }
    }
}

@Composable
fun EmailCapsuleButton(height: Dp, onClick: () -> Unit) {
    ProviderCapsule(Strings.pick("用邮箱登录", "Continue with email"), height, onClick) {
        Icon(Icons.Filled.Email, null, Modifier.size(18.dp), tint = Color.Black)
    }
}

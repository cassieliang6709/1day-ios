package com.cassie.oneday.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.notNow
import com.cassie.oneday.i18n.recordTogether
import com.cassie.oneday.i18n.signInBody
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay

// Ports Views/Settings/SignInView.swift (Google and email: no AppleSignInButton, no DEBUG test identity).
@Composable
fun SignInScreen(nav: NavController) {
    SignInContent(
        onSignedIn = { nav.popBackStack() }, onNotNow = { nav.popBackStack() },
        onEmail = { nav.navigate(Routes.EMAIL_SIGN_IN) },
    )
}

// Also shown as a sheet by first-run onboarding, which runs before the nav host exists.
@Composable
fun SignInContent(onSignedIn: () -> Unit, onNotNow: () -> Unit, onEmail: () -> Unit, modifier: Modifier = Modifier.fillMaxSize()) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier.background(OneDay.colors.canvas).navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Spacer(Modifier.weight(1f))
        // SF person.2.circle.fill in the brand gradient: a filled disc with the people cut out.
        Box(Modifier.size(52.dp).clip(CircleShape).background(OneDay.colors.brandGradient), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.People, null, Modifier.size(30.dp), tint = Color.White)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(Strings.recordTogether, color = OneDay.colors.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(Strings.signInBody, color = OneDay.colors.inkSoft, fontSize = 15.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.weight(1f))

        errorMessage?.let { Text(it, color = Color.Red, fontSize = 13.sp, textAlign = TextAlign.Center) }
        GoogleCapsuleButton(50.dp, onSignedIn = onSignedIn, onError = { errorMessage = it })
        EmailCapsuleButton(50.dp, onEmail)
        Box(
            Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onNotNow).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(Strings.notNow, color = OneDay.colors.brandText, fontSize = 15.sp)
        }
    }
}

package com.cassie.oneday.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.GoogleSignInButton
import com.cassie.oneday.ui.design.SoftActionButton
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.design.TextActionButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.launch

// Ports Views/Settings/SignInView.swift (Google and email: no AppleSignInButton, no DEBUG test identity).
@Composable
fun SignInScreen(nav: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(OneDay.colors.canvas).navigationBarsPadding().padding(OneDaySpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))

        Icon(Icons.Filled.People, null, Modifier.size(52.dp), tint = OneDay.colors.brand)
        Spacer(Modifier.height(OneDaySpace.l))
        Text(Strings.pick("一起记录", "Record together"), style = OneDayType.title, color = OneDay.colors.ink)
        Spacer(Modifier.height(OneDaySpace.s))
        Text(
            Strings.pick(
                "登录后朋友就能看到每段视频是谁拍的。\n我们只使用你的名字。",
                "Sign in so friends can see who filmed each clip.\nWe only use your name.",
            ),
            style = OneDayType.body, color = OneDay.colors.inkSoft, textAlign = TextAlign.Center,
        )

        Spacer(Modifier.weight(1f))

        errorMessage?.let {
            Text(it, style = OneDayType.caption, color = Color.Red, textAlign = TextAlign.Center)
            Spacer(Modifier.height(OneDaySpace.s))
        }

        GoogleSignInButton(
            onClick = {
                if (loading) return@GoogleSignInButton
                loading = true
                errorMessage = null
                scope.launch {
                    when (val outcome = requestGoogleSignIn(context)) {
                        is GoogleSignInOutcome.Success -> {
                            val account = OneDayApp.instance.account
                            if (account.displayName.value.isEmpty() && !outcome.displayName.isNullOrBlank()) {
                                account.setDisplayName(outcome.displayName)
                            }
                            loading = false
                            nav.popBackStack()
                        }
                        GoogleSignInOutcome.Cancelled -> loading = false
                        GoogleSignInOutcome.Failed -> {
                            loading = false
                            errorMessage = Strings.pick("没登上，再试一次", "Couldn't sign in. Try again.")
                        }
                    }
                }
            },
            height = 50,
        )
        Spacer(Modifier.height(OneDaySpace.s))
        SoftActionButton(
            Strings.pick("用邮箱登录", "Continue with email"),
            onClick = { nav.navigate(Routes.EMAIL_SIGN_IN) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(OneDaySpace.s))

        TextActionButton(Strings.pick("先不了", "Not now"), onClick = { nav.popBackStack() })
    }
}

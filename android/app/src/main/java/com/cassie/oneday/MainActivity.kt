package com.cassie.oneday

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.cassie.oneday.api.Ids
import androidx.compose.foundation.isSystemInDarkTheme
import com.cassie.oneday.ui.onboarding.FirstRunGate
import com.cassie.oneday.ui.settings.AppAppearance
import com.cassie.oneday.ui.settings.savedAppearance
import com.cassie.oneday.ui.settings.savedSkin
import com.cassie.oneday.ui.shell.RootShell
import com.cassie.oneday.ui.theme.OneDayTheme

class MainActivity : ComponentActivity() {
    private val pendingJoin = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val appearance = savedAppearance(this)
            val dark = when (appearance) {
                AppAppearance.LIGHT -> false
                AppAppearance.DARK -> true
                AppAppearance.SYSTEM -> isSystemInDarkTheme()
            }
            OneDayTheme(skin = savedSkin(this), dark = dark) {
                FirstRunGate {
                    RootShell(pendingJoin = pendingJoin.value, onJoinHandled = { pendingJoin.value = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "oneday" && data.host == "join") {
            pendingJoin.value = data.getQueryParameter("code")?.let(Ids::normalizeInvite)
        }
    }
}

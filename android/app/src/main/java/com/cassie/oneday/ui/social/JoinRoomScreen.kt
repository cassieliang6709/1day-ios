package com.cassie.oneday.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import kotlinx.coroutines.CancellationException

// The home screen joins from a bottom sheet. This route only serves invite links
// (oneday://join?code=…): like iOS consumePendingJoinCode it joins straight away behind the
// "Joining…" card, and falls back to the code sheet when the link carried no usable code.
@Composable
fun JoinRoomScreen(code: String?, nav: NavController) {
    val session by OneDayApp.instance.account.session.collectAsState()
    var pendingCode by rememberSaveable { mutableStateOf<String?>(code?.let { normalizeInviteInput(it) }?.takeIf { it.length == 6 }) }
    var joining by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var askedSignIn by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(session == null) {
        if (session != null) return@LaunchedEffect
        if (askedSignIn) nav.popBackStack() else nav.navigate(Routes.SIGN_IN)
        askedSignIn = true
    }
    LaunchedEffect(pendingCode, session != null) {
        val target = pendingCode ?: return@LaunchedEffect
        if (session == null) return@LaunchedEffect
        joining = true
        try {
            val room = joinRoomByCode(target)
            nav.navigate(Routes.room(room.code)) { popUpTo(Routes.TABS) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: JoinFailure) {
            error = e.userMessage
        } finally {
            joining = false
            pendingCode = null
        }
    }

    Box(Modifier.fillMaxSize().background(OneDay.colors.canvas), contentAlignment = Alignment.Center) {
        if (joining) {
            JoiningOverlay(onCancel = { nav.popBackStack() })
        } else if (error == null) {
            JoinInviteSheet(
                initialCode = code.orEmpty(),
                onCancel = { nav.popBackStack() },
                onJoin = { pendingCode = it },
            )
        }
        error?.let { message -> JoinErrorAlert(message) { error = null } }
    }
}

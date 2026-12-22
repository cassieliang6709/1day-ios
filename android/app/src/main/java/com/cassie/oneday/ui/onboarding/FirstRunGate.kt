package com.cassie.oneday.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.ui.settings.EmailSignInContent
import com.cassie.oneday.ui.settings.SignInContent
import com.cassie.oneday.ui.theme.OneDay

private const val PREFS_NAME = "oneday.onboarding"
private const val COMPLETED_KEY = "completed.v1"

private enum class FirstRunStep { WELCOME, PERMISSIONS, AVATAR }

// iOS RootView.needsOnboarding: first launch with nothing filmed or joined yet. Being signed in also
// counts as set up here, because Android loses the session on reinstall, so a signed-in person
// is someone updating the app rather than a newcomer.
private fun needsOnboarding(context: Context): Boolean {
    val app = OneDayApp.instance
    val done = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(COMPLETED_KEY, false)
    return !done && app.account.session.value == null && app.library.clips.value.isEmpty() &&
        RoomRepository.rooms.value.isEmpty()
}

private fun markOnboarded(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(COMPLETED_KEY, true).apply()
}

private fun cameraNotGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED

@Composable
fun FirstRunGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var needed by rememberSaveable { mutableStateOf(needsOnboarding(context)) }
    if (!needed) {
        content()
        return
    }
    FirstRunFlow(onFinish = {
        markOnboarded(context)
        needed = false
    })
}

// iOS FirstRunOnboardingView: welcome, then the permission primer if the camera hasn't been asked,
// then avatar setup if there's no avatar yet.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FirstRunFlow(onFinish: () -> Unit) {
    val context = LocalContext.current
    val app = OneDayApp.instance
    val session by app.account.session.collectAsState()
    var step by rememberSaveable { mutableStateOf(FirstRunStep.WELCOME) }
    var signingIn by rememberSaveable { mutableStateOf(false) }
    var emailOpen by rememberSaveable { mutableStateOf(false) }

    fun afterPermissions() {
        if (app.avatar.version.value == null) step = FirstRunStep.AVATAR else onFinish()
    }
    fun continueSetup() {
        if (cameraNotGranted(context)) step = FirstRunStep.PERMISSIONS else afterPermissions()
    }
    fun closeSheet() {
        signingIn = false
        emailOpen = false
    }

    when (step) {
        FirstRunStep.WELCOME -> FirstRunWelcome(
            signedIn = session != null, onStart = onFinish, onSolo = ::continueSetup, onHaveAccount = { signingIn = true },
        )
        FirstRunStep.PERMISSIONS -> PermissionPrimer(onDone = ::afterPermissions)
        FirstRunStep.AVATAR -> AvatarSetup(onFinish = onFinish)
    }

    if (signingIn) {
        ModalBottomSheet(
            onDismissRequest = ::closeSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = OneDay.colors.canvas,
        ) {
            if (emailOpen) {
                EmailSignInContent(onCancel = { emailOpen = false }, onSignedIn = { closeSheet(); continueSetup() })
            } else {
                // iOS signInGate presents SignInView at the .medium detent.
                SignInContent(
                    onSignedIn = { closeSheet(); continueSetup() }, onNotNow = ::closeSheet, onEmail = { emailOpen = true },
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.55f),
                )
            }
        }
    }
}

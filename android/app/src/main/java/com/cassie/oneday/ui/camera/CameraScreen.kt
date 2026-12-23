package com.cassie.oneday.ui.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.draftKept
import com.cassie.oneday.i18n.freeformSlot
import com.cassie.oneday.i18n.recordingFailed
import com.cassie.oneday.i18n.sentToRooms
import com.cassie.oneday.media.ClipRecorder
import com.cassie.oneday.media.RecorderState
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.theme.OneDaySpace
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Date

// Entry point wired into RootShell's camera tab. Ports ios/AISetlog/Views/CameraTabView.swift and
// RecordClipView.swift's free-form flow: ask for the camera (and the mic, optional), film a 2 s
// take, review it with a caption, then keep it in "我的" or send it to the ticked rooms.
@Composable
fun CameraScreen(@Suppress("UNUSED_PARAMETER") nav: NavController, onClose: () -> Unit, onRecordingChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val recorder = remember { ClipRecorder(context) }
    val title = Strings.freeformSlot

    var hasCamera by remember { mutableStateOf(granted(context, Manifest.permission.CAMERA)) }
    var hasAudio by remember { mutableStateOf(granted(context, Manifest.permission.RECORD_AUDIO)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        asked = true
        hasCamera = grants[Manifest.permission.CAMERA] ?: hasCamera
        hasAudio = grants[Manifest.permission.RECORD_AUDIO] ?: hasAudio
    }
    LifecycleResumeEffect(Unit) {
        hasCamera = granted(context, Manifest.permission.CAMERA)
        hasAudio = granted(context, Manifest.permission.RECORD_AUDIO)
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) {
        if (!asked && (!hasCamera || !hasAudio)) {
            launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    var toast by remember { mutableStateOf<String?>(null) }
    fun showToast(text: String) {
        toast = text
        scope.launch {
            delay(1900)
            if (toast == text) toast = null
        }
    }

    var take by remember { mutableStateOf<File?>(null) }
    var takenAt by remember { mutableStateOf<Date?>(null) }
    var caption by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var rooms by remember { mutableStateOf<List<RoomBody>>(emptyList()) }
    LaunchedEffect(Unit) { rooms = sendableRooms() }

    val state by recorder.state.collectAsState()
    LaunchedEffect(state) { onRecordingChange(state == RecorderState.RECORDING) }
    DisposableEffect(Unit) { onDispose { onRecordingChange(false) } }

    val failures by recorder.failureCount.collectAsState()
    LaunchedEffect(failures) {
        if (failures == 0) return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.Reject)
        showToast(Strings.recordingFailed)
    }

    fun clearReview() {
        take = null
        takenAt = null
        caption = ""
        picked = emptySet()
    }

    // RootShellView keeps an unfiled take as a draft when the user leaves the camera tab mid-review.
    val pendingTake by rememberUpdatedState(take)
    val pendingCaption by rememberUpdatedState(caption)
    val pendingAt by rememberUpdatedState(takenAt)
    DisposableEffect(Unit) {
        onDispose {
            pendingTake?.let { file -> CapturedTakes.keep(context, file, pendingCaption, pendingAt ?: Date(), emptySet()) }
        }
    }

    val bottomInset = OneDaySpace.tabBarClearance + 8.dp
    Box(Modifier.fillMaxSize()) {
        CameraBackdrop()
        Box(Modifier.fillMaxSize().navigationBarsPadding()) {
            val file = take
            when {
                file != null -> ReviewScreen(
                    file = file,
                    title = title,
                    recordedAt = takenAt,
                    caption = caption,
                    onCaptionChange = { caption = it },
                    rooms = rooms,
                    picked = picked,
                    onToggleRoom = { code -> picked = if (code in picked) picked - code else picked + code },
                    bottomInset = bottomInset,
                    onClose = onClose,
                    onRetake = {
                        file.delete()
                        take = null
                        takenAt = null
                        recorder.retake()
                    },
                    onDiscard = {
                        file.delete()
                        clearReview()
                        recorder.retake()
                    },
                    onDone = {
                        val sendTo = picked.intersect(rooms.map { it.code }.toSet())
                        CapturedTakes.keep(context, file, caption, takenAt ?: Date(), sendTo)
                        clearReview()
                        recorder.retake()
                        showToast(if (sendTo.isEmpty()) Strings.draftKept else Strings.sentToRooms)
                    },
                )
                hasCamera -> CaptureScreen(
                    recorder = recorder,
                    title = title,
                    hasAudio = hasAudio,
                    bottomInset = bottomInset,
                    onClose = onClose,
                    onOpenSettings = { openAppSettings(context) },
                    onRecorded = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        takenAt = recorder.recordedAt.value
                        take = it
                    },
                )
                asked -> CameraUnavailableView(title, denied = true, onClose = onClose) { openAppSettings(context) }
                else -> CameraLoadingView(title, onClose)
            }
        }
        CameraToast(toast)
    }
}

private fun granted(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

// ClipFiling.rooms: every shared room I'm in, newest first.
private suspend fun sendableRooms(): List<RoomBody> {
    val app = OneDayApp.instance
    if (app.account.session.value == null) return emptyList()
    val mine = runCatching { app.rooms.myRooms() }.getOrNull() ?: return emptyList()
    return (mine.memberCodes + mine.owned.map { it.code }).distinct()
        .mapNotNull { code -> runCatching { app.rooms.fetchRoom(code) }.getOrNull() }
        .sortedByDescending { it.startDate ?: 0L }
}

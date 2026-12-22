package com.cassie.oneday.ui.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.media.CameraStyle
import com.cassie.oneday.media.CameraStyleBaker
import com.cassie.oneday.media.aspectRatio
import com.cassie.oneday.media.ClipRecorder
import com.cassie.oneday.media.ClipUploadWorker
import com.cassie.oneday.model.Caption
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

// Entry point wired into RootShell's camera tab. Ports ios/AISetlog/Views/CameraTabView.swift +
// Home/PermissionPrimerView.swift: request camera/mic once, then run capture -> review -> keep/send.
@Composable
fun CameraScreen(nav: NavController, onClose: () -> Unit, onRecordingChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val app = remember { OneDayApp.instance }
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var hasAudioPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true
        hasAudioPermission = grants[Manifest.permission.RECORD_AUDIO] == true
    }

    var recordedFile by remember { mutableStateOf<File?>(null) }
    var rooms by remember { mutableStateOf<List<RoomBody>>(emptyList()) }
    val recorder = remember { ClipRecorder(context) }

    LaunchedEffect(Unit) {
        if (app.account.session.value == null) return@LaunchedEffect
        rooms = runCatching { app.rooms.myRooms() }.getOrNull()?.let { body ->
            (body.memberCodes + body.owned.map { it.code }).distinct()
                .mapNotNull { code -> runCatching { app.rooms.fetchRoom(code) }.getOrNull() }
        } ?: emptyList()
    }

    // Hides the floating tab bar whenever a clip is in hand (recording or reviewing), per the task brief.
    LaunchedEffect(recordedFile) { onRecordingChange(recordedFile != null) }

    if (!hasCameraPermission || !hasAudioPermission) {
        PermissionPrimer {
            launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
        return
    }

    val file = recordedFile
    val aspect = CameraStyle.default.aspectRatio(true) ?: (3f / 4f)
    Box(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        if (file == null) {
            CaptureScreen(
                recorder = recorder,
                aspectRatio = aspect,
                cameraStyle = CameraStyle.default,
                onClose = onClose,
                onRecorded = { recordedFile = it },
            )
        } else {
            ReviewScreen(
                file = file,
                cameraStyle = CameraStyle.default,
                aspectRatio = aspect,
                rooms = rooms,
                onRetake = {
                    file.delete()
                    recordedFile = null
                    recorder.retake()
                },
                onDiscard = {
                    file.delete()
                    recordedFile = null
                    recorder.retake()
                },
                onKeep = { caption, roomCodes ->
                    keepClip(context, scope, file, caption, roomCodes) {
                        recordedFile = null
                        recorder.retake()
                    }
                },
            )
        }
    }
}

// Bakes the camcorder frame, copies the result into the personal library ("我的"), and enqueues an
// upload per ticked room. Mirrors RecordClipView+Lifecycle.swift's keepAsDraft + finishFreeTake.
private fun keepClip(
    context: Context,
    scope: CoroutineScope,
    file: File,
    caption: Caption?,
    roomCodes: Set<String>,
    onDone: () -> Unit,
) {
    val app = OneDayApp.instance
    scope.launch(Dispatchers.Default) {
        val baked = runCatching { CameraStyleBaker.bake(context, file, CameraStyle.default, portrait = true) }
            .getOrDefault(file)
        val id = UUID.randomUUID().toString().uppercase()
        val libraryFile = File(app.library.dir, "$id.mp4")
        baked.copyTo(libraryFile, overwrite = true)
        if (baked != file) baked.delete()
        file.delete()

        val captions = if (caption != null) listOf(caption) else emptyList()
        app.library.add(
            LocalClip(
                id = id,
                fileName = libraryFile.name,
                recordedAt = System.currentTimeMillis(),
                captionsJson = Caption.cloudJson(captions),
                overlayText = Caption.firstText(captions),
                orientation = "portrait",
                cameraStyle = CameraStyle.default.wire,
            ),
        )
        roomCodes.forEach { code -> ClipUploadWorker.enqueue(context, id, code) }

        withContext(Dispatchers.Main) { onDone() }
    }
}

@Composable
private fun PermissionPrimer(onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().background(OneDay.colors.canvas).padding(28.dp)) {
        Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.Center) {
            PermissionRow(Icons.Filled.CameraAlt, Strings.pick("相机", "Camera"))
            Spacer(Modifier.height(28.dp))
            PermissionRow(Icons.Filled.Notifications, Strings.pick("通知", "Notifications"))
        }
        PrimaryActionButton(text = Strings.pick("好的", "OK"), onClick = onContinue)
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = OneDay.colors.brandText, modifier = Modifier.padding(end = OneDaySpace.l))
        Text(text, style = OneDayType.title, color = OneDay.colors.ink)
    }
}

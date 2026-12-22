package com.cassie.oneday.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.media.CameraStyle
import com.cassie.oneday.media.ClipRecorder
import com.cassie.oneday.media.RecorderState
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import kotlinx.coroutines.delay
import java.io.File

// Ports ios/AISetlog/Views/Record/{RecordClipView+Camera,CenteredCaptureControl}.swift: the live
// viewfinder, flip/torch/zoom controls, the clip-length picker (2/5/10s), and the countdown-ring
// shutter that auto-stops recording at the chosen length.
@Composable
fun CaptureScreen(
    recorder: ClipRecorder,
    aspectRatio: Float,
    cameraStyle: CameraStyle,
    onClose: () -> Unit,
    onRecorded: (File) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(recorder) {
        recorder.bind(lifecycleOwner)
        onDispose { recorder.release() }
    }

    val state by recorder.state.collectAsState()
    val torchOn by recorder.torchOn.collectAsState()
    val hasFlash by recorder.hasFlash.collectAsState()
    val isFront by recorder.isFrontCamera.collectAsState()
    val zoomRatio by recorder.zoomRatio.collectAsState()
    val zoomRange by recorder.zoomRange.collectAsState()
    var clipLength by remember { mutableStateOf(ClipLength.TINY) }
    var progress by remember { mutableFloatStateOf(0f) }
    var pendingFile by remember { mutableStateOf<File?>(null) }

    DisposableEffect(state) {
        onDispose {}
    }

    androidx.compose.runtime.LaunchedEffect(state, clipLength) {
        if (state == RecorderState.RECORDING) {
            val totalMs = clipLength.seconds * 1000L
            val start = System.currentTimeMillis()
            while (recorder.state.value == RecorderState.RECORDING) {
                val elapsed = System.currentTimeMillis() - start
                progress = (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
                if (elapsed >= totalMs) {
                    recorder.stopRecording()
                    break
                }
                delay(50)
            }
        } else {
            progress = 0f
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            GlassButton(Icons.Filled.Close, Strings.pick("关闭相机", "Close camera"), onClick = onClose)
            Text(Strings.pick("自由拍摄", "Free-form"), color = com.cassie.oneday.ui.theme.OneDay.colors.ink, style = com.cassie.oneday.ui.theme.OneDayType.subhead)
            Box(Modifier.size(44.dp))
        }

        Spacer(Modifier.height(OneDaySpace.s))

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CameraFrame(
                aspectRatio = aspectRatio,
                cameraStyle = cameraStyle,
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(recorder) {
                        var startZoom = zoomRatio
                        detectTransformGestures { _, _, zoom, _ ->
                            startZoom *= zoom
                            recorder.setZoom(startZoom)
                        }
                    },
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = {
                        PreviewView(it).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            controller = recorder.controller
                        }
                    },
                )
            }

            if (zoomRange.endInclusive > zoomRange.start + 0.01f) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 76.dp)) {
                    ZoomControlRow(zoomRatio, zoomRange) { recorder.setZoom(it) }
                }
            }
        }

        Spacer(Modifier.height(OneDaySpace.m))

        ClipLengthPicker(clipLength, enabled = state != RecorderState.RECORDING) { clipLength = it }

        Spacer(Modifier.height(OneDaySpace.s))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                GlassButton(Icons.Filled.Cameraswitch, Strings.pick("切换前后摄像头", "Flip camera"), enabled = state == RecorderState.READY) {
                    recorder.flipCamera()
                }
            }

            Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                ShutterButton(
                    recording = state == RecorderState.RECORDING,
                    progress = progress,
                    enabled = state == RecorderState.READY || state == RecorderState.RECORDING,
                ) {
                    if (state == RecorderState.RECORDING) {
                        recorder.stopRecording()
                    } else if (state == RecorderState.READY) {
                        val file = File(context.cacheDir, "capture-${System.currentTimeMillis()}.mp4")
                        pendingFile = file
                        recorder.startRecording(file) { event ->
                            if (event is androidx.camera.video.VideoRecordEvent.Finalize) {
                                if (!event.hasError()) pendingFile?.let(onRecorded)
                                pendingFile = null
                            }
                        }
                    }
                }
            }

            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                GlassButton(
                    if (torchOn) Icons.Filled.Bolt else Icons.Filled.FlashOff,
                    Strings.pick("闪光灯", "Flash"),
                    enabled = hasFlash,
                ) { recorder.toggleTorch() }
            }
        }

        Spacer(Modifier.height(OneDaySpace.tabBarClearance))
    }
}

@Composable
private fun ClipLengthPicker(selected: ClipLength, enabled: Boolean, onSelect: (ClipLength) -> Unit) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        ClipLength.entries.forEach { length ->
            val on = length == selected
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (on) OneDay.colors.brand else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(length) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(length.label, color = Color.White, style = com.cassie.oneday.ui.theme.OneDayType.caption)
            }
        }
    }
}

@Composable
private fun GlassButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = if (enabled) 0.32f else 0.16f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Color.White.copy(alpha = if (enabled) 1f else 0.5f), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ShutterButton(recording: Boolean, progress: Float, enabled: Boolean, onClick: () -> Unit) {
    val brand = OneDay.colors.brand
    Box(
        Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (recording) {
            Canvas(Modifier.size(68.dp)) {
                drawCircle(color = Color(0xFFE0E0E0), style = Stroke(4.dp.toPx()))
                drawArc(
                    color = brand,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        } else {
            Box(Modifier.size(66.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f)))
            Box(Modifier.size(50.dp).clip(CircleShape).background(brand))
        }
    }
}

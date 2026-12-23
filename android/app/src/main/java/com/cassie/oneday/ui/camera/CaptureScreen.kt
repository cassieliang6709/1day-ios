package com.cassie.oneday.ui.camera

import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.cameraFlash
import com.cassie.oneday.i18n.captureState
import com.cassie.oneday.i18n.dualCamera
import com.cassie.oneday.i18n.flipCamera
import com.cassie.oneday.i18n.noSoundOpenSettings
import com.cassie.oneday.i18n.seconds
import com.cassie.oneday.i18n.stopRecording
import com.cassie.oneday.media.CameraStyle
import com.cassie.oneday.media.CameraZoom
import com.cassie.oneday.media.aspectRatio
import com.cassie.oneday.media.ClipRecorder
import com.cassie.oneday.media.RecorderState
import com.cassie.oneday.ui.theme.OneDay
import java.io.File
import kotlin.math.ceil

// RecordClipView.takeSeconds: every free-form take is exactly two seconds.
const val TAKE_SECONDS = 2.0

// Ports ios/AISetlog/Views/Record/RecordClipView+Camera.swift: viewfinder in the camera shell,
// zoom chips above the burn-in, and the shutter row (flip + torch on the right).
@Composable
fun CaptureScreen(
    recorder: ClipRecorder,
    title: String,
    hasAudio: Boolean,
    bottomInset: androidx.compose.ui.unit.Dp,
    onClose: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    onRecorded: (File) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(recorder) {
        recorder.bind(lifecycleOwner)
        onDispose { recorder.release() }
    }
    val state by recorder.state.collectAsState()
    // IDLE must already show the PreviewView: LifecycleCameraController only binds the camera once a
    // PreviewView is attached, so a spinner in its place would leave the camera unbound forever.
    when (state) {
        RecorderState.UNAVAILABLE -> CameraUnavailableView(title, denied = false, onClose = onClose) {
            recorder.retry(lifecycleOwner)
        }
        else -> CameraLive(recorder, state, title, hasAudio, bottomInset, onClose, onOpenSettings, onRecorded)
    }
}

@Composable
private fun CameraLive(
    recorder: ClipRecorder,
    state: RecorderState,
    title: String,
    hasAudio: Boolean,
    bottomInset: androidx.compose.ui.unit.Dp,
    onClose: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    onRecorded: (File) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val torchOn by recorder.torchOn.collectAsState()
    val hasFlash by recorder.hasFlash.collectAsState()
    val zoom by recorder.zoomRatio.collectAsState()
    val zoomRange by recorder.zoomRange.collectAsState()
    val recordedAt by recorder.recordedAt.collectAsState()
    val dualSupported by recorder.dualSupported.collectAsState()
    val isDual by recorder.isDual.collectAsState()
    val isSwapped by recorder.isSwapped.collectAsState()
    val inset by recorder.insetRect.collectAsState()
    val currentZoom by rememberUpdatedState(zoom)
    var stopRequested by remember { mutableStateOf(false) }
    var showsZoomSlider by remember { mutableStateOf(false) }
    val recording = state == RecorderState.RECORDING
    val ready = state == RecorderState.READY

    LaunchedEffect(state) {
        if (state == RecorderState.READY) stopRequested = false
        if (state == RecorderState.RECORDING) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun startCapture() {
        if (!ready) return
        stopRequested = false
        val file = File(context.cacheDir, "capture-${System.currentTimeMillis()}.mp4")
        recorder.startRecording(file, TAKE_SECONDS, hasAudio) { onRecorded(it) }
    }

    fun capturePressed() {
        if (stopRequested) return
        if (recording) {
            stopRequested = true
            recorder.stopRecording()
        } else {
            startCapture()
        }
    }

    CameraLiveLayout(
        chrome = CameraChromeState(
            title = title,
            recording = recording,
            ready = ready,
            stopRequested = stopRequested,
            recordedAt = recordedAt,
            hasAudio = hasAudio,
            torchOn = torchOn,
            hasFlash = hasFlash,
            zoom = zoom,
            zoomRange = zoomRange,
            showsZoomSlider = showsZoomSlider,
            dualSupported = dualSupported,
            isDual = isDual,
        ),
        bottomInset = bottomInset,
        onClose = onClose,
        onOpenSettings = onOpenSettings,
        onCapture = ::capturePressed,
        onFlip = { recorder.flipCamera() },
        onTorch = { recorder.toggleTorch() },
        onZoom = { recorder.setZoom(it) },
        onPinch = { scale -> recorder.setZoom(currentZoom * scale) },
        onShowsZoomSlider = { showsZoomSlider = it },
        onDual = { recorder.setDual(!isDual) },
    ) {
        if (isDual) {
            DualCameraStage(
                backPreview = recorder.dual.backPreview,
                frontPreview = recorder.dual.frontPreview,
                swapped = isSwapped,
                inset = inset,
                editable = ready,
                onInsetChange = recorder::setInset,
                onTapInset = recorder::flipCamera,
            )
            return@CameraLiveLayout
        }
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
}

// Everything the live camera screen shows, so the layout can be drawn without a camera (screenshot tests).
data class CameraChromeState(
    val title: String,
    val recording: Boolean,
    val ready: Boolean,
    val stopRequested: Boolean,
    val recordedAt: java.util.Date?,
    val hasAudio: Boolean,
    val torchOn: Boolean,
    val hasFlash: Boolean,
    val zoom: Float,
    val zoomRange: ClosedFloatingPointRange<Float>,
    val showsZoomSlider: Boolean,
    val dualSupported: Boolean = false,
    val isDual: Boolean = false,
)

@Composable
fun CameraLiveLayout(
    chrome: CameraChromeState,
    bottomInset: androidx.compose.ui.unit.Dp,
    onClose: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    onCapture: () -> Unit,
    onFlip: () -> Unit,
    onTorch: () -> Unit,
    onZoom: (Float) -> Unit,
    onPinch: (Float) -> Unit,
    onShowsZoomSlider: (Boolean) -> Unit,
    onDual: () -> Unit = {},
    preview: @Composable () -> Unit,
) {
    val title = chrome.title
    val recording = chrome.recording
    val ready = chrome.ready
    val stopRequested = chrome.stopRequested
    val recordedAt = chrome.recordedAt
    val hasAudio = chrome.hasAudio
    val torchOn = chrome.torchOn
    val hasFlash = chrome.hasFlash
    val zoom = chrome.zoom
    val zoomRange = chrome.zoomRange
    val showsZoomSlider = chrome.showsZoomSlider
    Column(
        Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomInset),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CameraTopBar(title, closeEnabled = !recording, onClose = onClose)

        val presets = CameraZoom.presets(zoomRange.start, zoomRange.endInclusive)
        CameraFrame(
            aspectRatio = CameraStyle.default.aspectRatio(true) ?: (3f / 4f),
            cameraStyle = CameraStyle.default,
            overlayTimestamp = recordedAt,
            modifier = Modifier
                .weight(1f, fill = false)
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, scale, _ -> onPinch(scale) }
                },
        ) {
            preview()
            if (!hasAudio) {
                CameraGlassCapsule(Modifier.align(Alignment.TopStart).padding(12.dp), onClick = onOpenSettings) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MicOff, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(Strings.noSoundOpenSettings, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (presets.size > 1) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = BURN_IN_HEIGHT)) {
                    ZoomControlRow(
                        presets = presets,
                        zoom = zoom,
                        min = zoomRange.start,
                        max = zoomRange.endInclusive,
                        showsSlider = showsZoomSlider,
                        onShowsSlider = onShowsZoomSlider,
                        onZoom = onZoom,
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (chrome.dualSupported) {
                    CameraGlassButton(
                        Icons.Filled.PictureInPictureAlt,
                        Strings.dualCamera,
                        enabled = ready && !recording,
                        tint = if (chrome.isDual) OneDay.colors.brand else Color.White,
                        selected = chrome.isDual,
                        onClick = onDual,
                    )
                }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (recording) {
                    CountdownRing(enabled = !stopRequested, onClick = onCapture)
                } else {
                    RecordButton(enabled = ready, onClick = onCapture)
                }
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                CameraGlassButton(Icons.Filled.FlipCameraAndroid, Strings.flipCamera, enabled = ready, onClick = onFlip)
                CameraGlassButton(
                    if (torchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    Strings.cameraFlash,
                    enabled = hasFlash,
                    tint = if (torchOn && hasFlash) CameraButter else Color.White,
                    onClick = onTorch,
                )
            }
        }
    }
}

private val BURN_IN_HEIGHT = 72.dp

// Color.oneDayButter: the lit torch glyph.
private val CameraButter = Color(0xFFFFCE73)

@Composable
private fun RecordButton(enabled: Boolean, onClick: () -> Unit) {
    val brand = OneDay.colors.brand
    val label = Strings.captureState(recording = false, secondsLabel = Strings.seconds(TAKE_SECONDS.toInt()))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        drawCircle(Color.White.copy(alpha = 0.55f), radius = 31.dp.toPx(), style = Stroke(4.dp.toPx()))
        drawCircle(brand, radius = 25.dp.toPx())
    }
}

@Composable
private fun CountdownRing(enabled: Boolean, onClick: () -> Unit) {
    val brand = OneDay.colors.brand
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween((TAKE_SECONDS * 1000).toInt(), easing = LinearEasing))
    }
    // The number follows the same clock as the arc so the two can never disagree.
    val remaining = ceil(TAKE_SECONDS * (1 - progress.value)).toInt()
    Box(
        Modifier
            .size(68.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = Strings.stopRecording },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(68.dp)) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2
            drawCircle(Color(0xFFE5E5EA), radius = size.minDimension / 2 - inset, style = Stroke(stroke))
            drawArc(
                brand,
                startAngle = -90f,
                sweepAngle = 360f * progress.value,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Text("$remaining", color = brand, fontSize = 28.sp, fontWeight = FontWeight.Black)
    }
}

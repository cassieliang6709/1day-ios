package com.cassie.oneday.media

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.TorchState
import androidx.camera.core.ZoomState
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.video.AudioConfig
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Date

enum class RecorderState { IDLE, UNAVAILABLE, READY, RECORDING }

// CameraX wrapper around LifecycleCameraController: preview + H.264/AAC mp4 video capture,
// front/back flip, zoom, torch. Mirrors the surface iOS ClipRecorder exposes to RecordClipView.
class ClipRecorder(private val context: Context) {
    val controller: LifecycleCameraController = LifecycleCameraController(context).apply {
        setEnabledUseCases(CameraController.VIDEO_CAPTURE)
        isPinchToZoomEnabled = false // CameraFrame's own pinch gesture drives zoom so it can clamp to presets
        isTapToFocusEnabled = true
    }

    private val _state = MutableStateFlow(RecorderState.IDLE)
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(false)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _torchOn = MutableStateFlow(false)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    private val _hasFlash = MutableStateFlow(false)
    val hasFlash: StateFlow<Boolean> = _hasFlash.asStateFlow()

    private val _zoomRatio = MutableStateFlow(1f)
    val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

    private val _zoomRange = MutableStateFlow(1f..1f)
    val zoomRange: StateFlow<ClosedFloatingPointRange<Float>> = _zoomRange.asStateFlow()

    private val _recordedAt = MutableStateFlow<Date?>(null)
    val recordedAt: StateFlow<Date?> = _recordedAt.asStateFlow()

    // Bumped on every failed take so the screen can show iOS's "recording failed" toast once per failure.
    private val _failureCount = MutableStateFlow(0)
    val failureCount: StateFlow<Int> = _failureCount.asStateFlow()

    private var recording: Recording? = null
    private var bound = false

    // Zoom state first arrives once the camera is actually bound, which is also the first moment
    // cameraInfo can answer whether there is a flash.
    private val zoomObserver = Observer<ZoomState> { z ->
        _zoomRange.value = z.minZoomRatio..z.maxZoomRatio
        _zoomRatio.value = z.zoomRatio
        _hasFlash.value = runCatching { controller.cameraInfo?.hasFlashUnit() }.getOrNull() == true
    }
    private val torchObserver = Observer<Int> { t -> _torchOn.value = t == TorchState.ON }

    fun bind(owner: LifecycleOwner) {
        if (bound) return
        bound = true
        _state.value = RecorderState.IDLE
        controller.cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        controller.bindToLifecycle(owner)
        controller.zoomState.observeForever(zoomObserver)
        controller.torchState.observeForever(torchObserver)
        val init = controller.initializationFuture
        // cameraInfo is still null here until the PreviewView attaches, so only a failed provider
        // start means the camera is unavailable.
        init.addListener(
            {
                if (!bound) return@addListener
                _state.value = if (runCatching { init.get() }.isSuccess) RecorderState.READY else RecorderState.UNAVAILABLE
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun flipCamera() {
        if (_state.value == RecorderState.RECORDING) return
        val toFront = !_isFrontCamera.value
        val selector = if (toFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        if (!controller.hasCamera(selector)) return
        controller.cameraSelector = selector
        _isFrontCamera.value = toFront
    }

    fun toggleTorch() {
        if (!_hasFlash.value) return
        controller.enableTorch(!_torchOn.value)
    }

    fun setZoom(ratio: Float) {
        val range = _zoomRange.value
        controller.setZoomRatio(ratio.coerceIn(range.start, range.endInclusive))
    }

    // The duration limit stops the take inside CameraX, so a busy main thread can't stretch a 2 s
    // clip; reaching it is the normal ending, not a failure.
    fun startRecording(output: File, seconds: Double, withAudio: Boolean, onFinished: (File) -> Unit) {
        if (_state.value != RecorderState.READY) return
        _recordedAt.value = Date()
        _state.value = RecorderState.RECORDING
        val options = FileOutputOptions.Builder(output)
            .setDurationLimitMillis((seconds * 1000).toLong())
            .build()
        val started = runCatching {
            controller.startRecording(
                options,
                AudioConfig.create(withAudio),
                ContextCompat.getMainExecutor(context),
            ) { event ->
                if (event is VideoRecordEvent.Finalize) {
                    _state.value = RecorderState.READY
                    recording = null
                    if (isUsable(event) && output.length() > 0) {
                        onFinished(output)
                    } else {
                        output.delete()
                        _recordedAt.value = null
                        _failureCount.value += 1
                    }
                }
            }
        }
        recording = started.getOrNull()
        if (started.isFailure) {
            _state.value = RecorderState.READY
            _recordedAt.value = null
            _failureCount.value += 1
        }
    }

    private fun isUsable(event: VideoRecordEvent.Finalize): Boolean =
        !event.hasError() || event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED

    fun retry(owner: LifecycleOwner) {
        release()
        bind(owner)
    }

    fun stopRecording() {
        recording?.stop()
    }

    fun retake() {
        _recordedAt.value = null
    }

    fun release() {
        if (!bound) return
        bound = false
        controller.zoomState.removeObserver(zoomObserver)
        controller.torchState.removeObserver(torchObserver)
        controller.unbind()
    }
}

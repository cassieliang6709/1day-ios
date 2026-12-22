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

enum class RecorderState { UNAVAILABLE, READY, RECORDING }

// CameraX wrapper around LifecycleCameraController: preview + H.264/AAC mp4 video capture,
// front/back flip, zoom, torch. Mirrors the surface iOS ClipRecorder exposes to RecordClipView.
class ClipRecorder(private val context: Context) {
    val controller: LifecycleCameraController = LifecycleCameraController(context).apply {
        setEnabledUseCases(CameraController.VIDEO_CAPTURE)
        isPinchToZoomEnabled = false // CameraFrame's own pinch gesture drives zoom so it can clamp to presets
        isTapToFocusEnabled = true
    }

    private val _state = MutableStateFlow(RecorderState.UNAVAILABLE)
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

    private var recording: Recording? = null
    private var bound = false

    private val zoomObserver = Observer<ZoomState> { z ->
        _zoomRange.value = z.minZoomRatio..z.maxZoomRatio
        _zoomRatio.value = z.zoomRatio
    }
    private val torchObserver = Observer<Int> { t -> _torchOn.value = t == TorchState.ON }

    fun bind(owner: LifecycleOwner) {
        if (bound) return
        bound = true
        controller.cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        controller.bindToLifecycle(owner)
        controller.zoomState.observeForever(zoomObserver)
        controller.torchState.observeForever(torchObserver)
        controller.initializationFuture.addListener(
            {
                _hasFlash.value = runCatching { controller.cameraInfo?.hasFlashUnit() }.getOrNull() == true
                _state.value = if (controller.cameraInfo != null) RecorderState.READY else RecorderState.UNAVAILABLE
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun flipCamera() {
        if (_state.value == RecorderState.RECORDING) return
        val toFront = !_isFrontCamera.value
        controller.cameraSelector = if (toFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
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

    fun startRecording(output: File, onEvent: (VideoRecordEvent) -> Unit) {
        if (_state.value != RecorderState.READY) return
        _recordedAt.value = Date()
        _state.value = RecorderState.RECORDING
        val options = FileOutputOptions.Builder(output).build()
        recording = controller.startRecording(
            options,
            AudioConfig.create(true),
            ContextCompat.getMainExecutor(context),
        ) { event ->
            onEvent(event)
            if (event is VideoRecordEvent.Finalize) {
                _state.value = RecorderState.READY
                recording = null
            }
        }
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

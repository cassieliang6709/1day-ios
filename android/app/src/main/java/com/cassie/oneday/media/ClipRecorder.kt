package com.cassie.oneday.media

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.TorchState
import androidx.camera.core.ZoomState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.video.AudioConfig
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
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

    // Dual mode: back and front together (iOS "前后同时拍"). The choice and the inset's spot
    // outlive a single take, as on iOS.
    private val _dualSupported = MutableStateFlow(false)
    val dualSupported: StateFlow<Boolean> = _dualSupported.asStateFlow()

    private val _isDual = MutableStateFlow(false)
    val isDual: StateFlow<Boolean> = _isDual.asStateFlow()

    private val _isSwapped = MutableStateFlow(false)
    val isSwapped: StateFlow<Boolean> = _isSwapped.asStateFlow()

    private val _insetRect = MutableStateFlow(loadInset())
    val insetRect: StateFlow<PiPRect> = _insetRect.asStateFlow()

    val dual = DualCameraSession(context)

    private var recording: Recording? = null
    private var bound = false
    private var dualBound = false
    private var owner: LifecycleOwner? = null
    private var provider: ProcessCameraProvider? = null
    private val scope = MainScope()

    // Zoom state first arrives once the camera is actually bound, which is also the first moment
    // cameraInfo can answer whether there is a flash.
    private val zoomObserver = Observer<ZoomState> { z ->
        _zoomRange.value = z.minZoomRatio..z.maxZoomRatio
        _zoomRatio.value = z.zoomRatio
        _hasFlash.value = runCatching { controller.cameraInfo?.hasFlashUnit() }.getOrNull() == true
    }
    private val torchObserver = Observer<Int> { t -> _torchOn.value = t == TorchState.ON }

    // Dual mode: zoom follows whichever camera fills the frame, as on iOS; the torch is the back
    // camera's, the only one with a flash.
    private val dualZoomObserver = Observer<ZoomState> { z ->
        _zoomRange.value = z.minZoomRatio..z.maxZoomRatio
        _zoomRatio.value = z.zoomRatio
    }
    private var dualZoomSource: LiveData<ZoomState>? = null
    private var dualTorchSource: LiveData<Int>? = null

    private fun dualMainCamera() = if (_isSwapped.value) dual.frontCamera else dual.backCamera

    private fun observeDualCameras() {
        dualZoomSource?.removeObserver(dualZoomObserver)
        dualTorchSource?.removeObserver(torchObserver)
        dualZoomSource = null
        dualTorchSource = null
        if (!dualBound) return
        dualZoomSource = dualMainCamera()?.cameraInfo?.zoomState?.also { it.observeForever(dualZoomObserver) }
        val back = dual.backCamera
        _hasFlash.value = back?.cameraInfo?.hasFlashUnit() == true
        dualTorchSource = back?.cameraInfo?.torchState?.also { it.observeForever(torchObserver) }
    }

    fun bind(owner: LifecycleOwner) {
        if (bound) return
        bound = true
        this.owner = owner
        _state.value = RecorderState.IDLE
        controller.cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        _isFrontCamera.value = false
        controller.zoomState.observeForever(zoomObserver)
        controller.torchState.observeForever(torchObserver)
        if (!_isDual.value) controller.bindToLifecycle(owner)
        val init = controller.initializationFuture
        // cameraInfo is still null here until the PreviewView attaches, so only a failed provider
        // start means the camera is unavailable.
        init.addListener(
            {
                if (!bound) return@addListener
                if (runCatching { init.get() }.isFailure) {
                    _state.value = RecorderState.UNAVAILABLE
                    return@addListener
                }
                provider = runCatching { ProcessCameraProvider.getInstance(context).get() }.getOrNull()
                _dualSupported.value = provider?.let { DualCameraSession.isSupported(it) } == true
                if (_isDual.value && !enterDual()) {
                    _isDual.value = false
                    controller.bindToLifecycle(owner)
                }
                _state.value = RecorderState.READY
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    // The single-camera PreviewView leaves the screen in dual mode, and on detach it asks the
    // provider to unbind its preview; in concurrent mode CameraX throws on that and the app dies.
    // Unhooking it while still in single mode makes that detach a no-op.
    private var previewView: PreviewView? = null

    fun attachPreview(view: PreviewView) {
        previewView = view
        view.controller = controller
    }

    fun setDual(on: Boolean) {
        if (_state.value != RecorderState.READY || on == _isDual.value) return
        val owner = owner ?: return
        if (on) {
            val view = previewView
            view?.controller = null
            controller.unbind()
            if (!enterDual()) {
                controller.bindToLifecycle(owner)
                view?.controller = controller
                return
            }
            previewView = null
            _isDual.value = true
        } else {
            leaveDual()
            _isDual.value = false
            _isSwapped.value = false
            controller.bindToLifecycle(owner)
        }
    }

    private fun enterDual(): Boolean {
        val provider = provider ?: return false
        val owner = owner ?: return false
        if (!_dualSupported.value) return false
        provider.unbindAll()
        dualBound = dual.bind(provider, owner)
        observeDualCameras()
        return dualBound
    }

    private fun leaveDual() {
        if (!dualBound) return
        dualBound = false
        observeDualCameras()
        _torchOn.value = false
        provider?.unbindAll()
    }

    fun setInset(rect: PiPRect) {
        val clamped = PiPInsetLayout.clamped(rect)
        _insetRect.value = clamped
        prefs().edit().putFloat("pipX", clamped.x).putFloat("pipY", clamped.y).putFloat("pipShare", clamped.share).apply()
    }

    private fun loadInset(): PiPRect {
        val p = prefs()
        if (!p.contains("pipShare")) return PiPInsetLayout.defaultRect()
        return PiPInsetLayout.clamped(PiPRect(p.getFloat("pipX", 0f), p.getFloat("pipY", 0f), p.getFloat("pipShare", 0f)))
    }

    private fun prefs() = context.getSharedPreferences("camera", Context.MODE_PRIVATE)

    fun flipCamera() {
        if (_state.value == RecorderState.RECORDING) return
        if (_isDual.value) {
            _isSwapped.value = !_isSwapped.value
            observeDualCameras()
            return
        }
        val toFront = !_isFrontCamera.value
        val selector = if (toFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        if (!controller.hasCamera(selector)) return
        controller.cameraSelector = selector
        _isFrontCamera.value = toFront
    }

    fun toggleTorch() {
        if (!_hasFlash.value) return
        if (dualBound) {
            dual.backCamera?.cameraControl?.enableTorch(!_torchOn.value)
            return
        }
        controller.enableTorch(!_torchOn.value)
    }

    fun setZoom(ratio: Float) {
        val range = _zoomRange.value
        val clamped = ratio.coerceIn(range.start, range.endInclusive)
        if (dualBound) {
            dualMainCamera()?.cameraControl?.setZoomRatio(clamped)
            return
        }
        controller.setZoomRatio(clamped)
    }

    // The duration limit stops the take inside CameraX, so a busy main thread can't stretch a 2 s
    // clip; reaching it is the normal ending, not a failure.
    fun startRecording(output: File, seconds: Double, withAudio: Boolean, onFinished: (File) -> Unit) {
        if (_state.value != RecorderState.READY) return
        _recordedAt.value = Date()
        _state.value = RecorderState.RECORDING
        if (dualBound) {
            startDualRecording(output, seconds, withAudio, onFinished)
            return
        }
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

    // If the merge fails the back camera's take is kept on its own, as iOS keeps the primary.
    private fun startDualRecording(output: File, seconds: Double, withAudio: Boolean, onFinished: (File) -> Unit) {
        val back = File(output.parentFile, "back-${output.name}")
        val front = File(output.parentFile, "front-${output.name}")
        dual.record(back, front, (seconds * 1000).toLong(), withAudio) { backFile, frontFile ->
            scope.launch {
                val composed = if (backFile != null && frontFile != null) {
                    PiPComposer.compose(
                        context, backFile, frontFile,
                        frontIsMain = _isSwapped.value,
                        inset = _insetRect.value,
                        aspect = CameraStyle.default.aspectRatio(true) ?: (3f / 4f),
                    )
                } else {
                    null
                }
                val kept = composed ?: backFile
                if (kept != null && kept != composed) frontFile?.delete()
                _state.value = RecorderState.READY
                if (kept != null && kept.renameTo(output)) {
                    onFinished(output)
                } else {
                    kept?.delete()
                    _recordedAt.value = null
                    _failureCount.value += 1
                }
            }
        }
    }

    private fun isUsable(event: VideoRecordEvent.Finalize): Boolean =
        !event.hasError() || event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED

    fun retry(owner: LifecycleOwner) {
        release()
        bind(owner)
    }

    fun stopRecording() {
        if (dualBound) dual.stop()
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
        // Concurrent mode only allows unbindAll, so drop the dual pair before the controller unbinds.
        leaveDual()
        controller.unbind()
    }
}

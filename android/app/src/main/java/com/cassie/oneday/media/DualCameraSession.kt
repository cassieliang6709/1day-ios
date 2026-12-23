package com.cassie.oneday.media

import android.annotation.SuppressLint
import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.ConcurrentCamera.SingleCameraConfig
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File

// Back and front cameras running at once, each with its own preview and its own recording, the
// Android counterpart of iOS's AVCaptureMultiCamSession. The two files are merged afterwards by
// PiPComposer, as on iOS, so the inset can be moved and swapped right up to the shutter.
class DualCameraSession(private val context: Context) {
    val backPreview: Preview = Preview.Builder().build()
    val frontPreview: Preview = Preview.Builder().build()

    // Two encoders run at once, so ask for 720p and let weaker phones step down instead of failing.
    private val backVideo = VideoCapture.withOutput(recorder())
    private val frontVideo = VideoCapture.withOutput(recorder())
    private val recordings = mutableListOf<Recording>()

    var backCamera: Camera? = null
        private set
    var frontCamera: Camera? = null
        private set

    private fun recorder(): Recorder = Recorder.Builder()
        .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
        .build()

    fun bind(provider: ProcessCameraProvider, owner: LifecycleOwner): Boolean {
        val pair = backFrontPair(provider) ?: return false
        val cameras = runCatching {
            provider.bindToLifecycle(
                listOf(
                    SingleCameraConfig(pair.first, group(backPreview, backVideo), owner),
                    SingleCameraConfig(pair.second, group(frontPreview, frontVideo), owner),
                ),
            ).cameras
        }.getOrNull() ?: return false
        backCamera = cameras.firstOrNull { it.cameraInfo.lensFacing == CameraSelector.LENS_FACING_BACK }
        frontCamera = cameras.firstOrNull { it.cameraInfo.lensFacing == CameraSelector.LENS_FACING_FRONT }
        return true
    }

    private fun group(vararg useCases: UseCase): UseCaseGroup =
        UseCaseGroup.Builder().apply { useCases.forEach { addUseCase(it) } }.build()

    // Only the back file carries sound: two recordings can't both hold the microphone, and iOS
    // likewise takes the audio from the primary camera.
    @SuppressLint("MissingPermission") // withAudio is only true once RECORD_AUDIO is granted
    fun record(back: File, front: File, millis: Long, withAudio: Boolean, onDone: (File?, File?) -> Unit) {
        val results = arrayOfNulls<File>(2)
        var finished = 0
        fun start(video: VideoCapture<Recorder>, file: File, audio: Boolean, slot: Int) {
            val options = FileOutputOptions.Builder(file).setDurationLimitMillis(millis).build()
            val pending = video.output.prepareRecording(context, options).apply { if (audio) withAudioEnabled() }
            recordings += pending.start(ContextCompat.getMainExecutor(context)) { event ->
                if (event !is VideoRecordEvent.Finalize) return@start
                val usable = !event.hasError() || event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
                if (usable && file.length() > 0) results[slot] = file else file.delete()
                finished += 1
                if (finished == 2) {
                    recordings.clear()
                    onDone(results[0], results[1])
                }
            }
        }
        runCatching {
            start(backVideo, back, withAudio, 0)
            start(frontVideo, front, false, 1)
        }.onFailure {
            recordings.forEach { it.stop() }
            recordings.clear()
            onDone(null, null)
        }
    }

    fun stop() {
        recordings.forEach { it.stop() }
    }

    companion object {
        fun isSupported(provider: ProcessCameraProvider): Boolean = backFrontPair(provider) != null

        private fun backFrontPair(provider: ProcessCameraProvider): Pair<CameraSelector, CameraSelector>? {
            val infos = runCatching { provider.availableConcurrentCameraInfos }.getOrNull() ?: return null
            for (combo in infos) {
                val back = combo.firstOrNull { it.lensFacing == CameraSelector.LENS_FACING_BACK }
                val front = combo.firstOrNull { it.lensFacing == CameraSelector.LENS_FACING_FRONT }
                if (back != null && front != null) return selector(back) to selector(front)
            }
            return null
        }

        private fun selector(info: CameraInfo): CameraSelector = info.cameraSelector
    }
}

package com.cassie.oneday.ui.camera

import android.content.Context
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.media.CameraStyle
import com.cassie.oneday.media.CameraStyleBaker
import com.cassie.oneday.media.ClipUploadWorker
import com.cassie.oneday.model.Caption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.Date
import java.util.UUID

// Mirrors RecordClipView+Lifecycle.swift's keepAsDraft / finishFreeTake: bake the camcorder frame,
// file the take in "我的", and queue one upload per ticked room. Runs outside the screen's scope so
// leaving the camera tab mid-bake still keeps the take.
object CapturedTakes {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun keep(context: Context, take: File, caption: String, recordedAt: Date, roomCodes: Set<String>) {
        val appContext = context.applicationContext
        val text = caption.trim().takeIf { it.isNotEmpty() }
        scope.launch {
            val app = OneDayApp.instance
            val baked = runCatching { CameraStyleBaker.bake(appContext, take, CameraStyle.default, recordedAt) }
                .getOrDefault(CameraStyleBaker.Baked(take, portrait = true))
            val id = UUID.randomUUID().toString().uppercase()
            val libraryFile = File(app.library.dir, "$id.mp4")
            baked.file.copyTo(libraryFile, overwrite = true)
            if (baked.file != take) baked.file.delete()
            take.delete()

            val captions = text?.let { listOf(Caption(id = UUID.randomUUID().toString().uppercase(), text = it)) }.orEmpty()
            app.library.add(
                LocalClip(
                    id = id,
                    fileName = libraryFile.name,
                    recordedAt = recordedAt.time,
                    captionsJson = Caption.cloudJson(captions),
                    overlayText = text,
                    orientation = if (baked.portrait) "portrait" else "landscape",
                    cameraStyle = CameraStyle.default.wire,
                ),
            )
            roomCodes.forEach { code -> ClipUploadWorker.enqueue(appContext, id, code) }
        }
    }
}

package com.cassie.oneday.ui.camera

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.done
import com.cassie.oneday.i18n.retake
import com.cassie.oneday.media.CameraStyle
import com.cassie.oneday.media.CameraStyleBaker
import com.cassie.oneday.media.aspectRatio
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.design.ToolButton
import com.cassie.oneday.ui.theme.OneDaySpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import kotlin.math.abs

// Ports ios/AISetlog/Views/Record/RecordClipView+Review.swift: the take loops inside the same camera
// shell with the caption typed straight onto the picture, rooms to send it to, then Retake / Done.
// A left swipe across the frame throws the take away.
@Composable
fun ReviewScreen(
    file: File,
    title: String,
    recordedAt: Date?,
    caption: String,
    onCaptionChange: (String) -> Unit,
    rooms: List<RoomBody>,
    picked: Set<String>,
    onToggleRoom: (String) -> Unit,
    bottomInset: Dp,
    onClose: (() -> Unit)?,
    onRetake: () -> Unit,
    onDiscard: () -> Unit,
    onDone: () -> Unit,
) {
    var portrait by remember(file) { mutableStateOf(true) }
    LaunchedEffect(file) { portrait = withContext(Dispatchers.IO) { isPortrait(file) } }
    val aspect = CameraStyle.default.aspectRatio(portrait) ?: (3f / 4f)

    Column(
        Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomInset),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CameraTopBar(title, closeEnabled = true, onClose = onClose)

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CameraFrame(
                aspectRatio = aspect,
                cameraStyle = CameraStyle.default,
                overlayTimestamp = recordedAt,
                modifier = Modifier
                    .pointerInput(file) {
                        var dx = 0f
                        var dy = 0f
                        detectDragGestures(
                            onDragStart = { dx = 0f; dy = 0f },
                            onDrag = { change, amount ->
                                dx += amount.x
                                dy += amount.y
                                change.consume()
                            },
                            onDragEnd = {
                                if (dx.toDp() < (-80).dp && abs(dy).toDp() < 80.dp) onDiscard()
                            },
                        )
                    },
            ) {
                LoopingClipPlayer(file)
                CaptionOverlayEditor(caption, onCaptionChange)
            }
        }

        RoomSendList(rooms, picked, onToggleRoom)

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(OneDaySpace.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolButton(Icons.Filled.Replay, Strings.retake, onRetake)
            Box(Modifier.weight(1f)) {
                PrimaryActionButton(text = Strings.done, onClick = onDone)
            }
        }
    }
}

private fun isPortrait(file: File): Boolean {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return true
        val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return true
        val r = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val (uw, uh) = CameraStyleBaker.uprightSize(w, h, r)
        uh >= uw
    } catch (e: RuntimeException) {
        true
    } finally {
        retriever.release()
    }
}

@Composable
internal fun LoopingClipPlayer(file: File) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            repeatMode = Player.REPEAT_MODE_ALL
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            PlayerView(it).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                // Let the thumbnail underneath show until the first frame instead of a black flash.
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                this.player = player
            }
        },
        update = { it.player = player },
    )
}

package com.cassie.oneday.ui.camera

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.media.CameraStyle
import com.cassie.oneday.model.Caption
import com.cassie.oneday.model.CaptionSticker
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.design.TextActionButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import java.io.File
import java.util.Date
import java.util.UUID

// Ports ios/AISetlog/Views/Record/{RecordClipView+Review,ClipPreviewView,CaptionEditors}.swift:
// looping playback, a draggable caption sticker, retake / keep, and (when there's somewhere to send
// it) a room picker. Left-swipe on the frame discards, matching RecordClipView+Review's DragGesture.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReviewScreen(
    file: File,
    cameraStyle: CameraStyle,
    aspectRatio: Float,
    rooms: List<RoomBody>,
    onRetake: () -> Unit,
    onDiscard: () -> Unit,
    onKeep: (Caption?, Set<String>) -> Unit,
) {
    var captionText by remember(file) { mutableStateOf("") }
    var sticker by remember(file) { mutableStateOf<CaptionSticker?>(null) }
    var selected by remember(file) { mutableStateOf(false) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var picked by remember(file) { mutableStateOf(setOf<String>()) }

    val caption = captionText.trim().takeIf { it.isNotEmpty() }?.let {
        Caption(id = UUID.randomUUID().toString().uppercase(), text = it, sticker = sticker)
    }

    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CameraFrame(
                aspectRatio = aspectRatio,
                cameraStyle = cameraStyle,
                overlayTimestamp = Date(file.lastModified()),
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { stageSize = it }
                    .pointerInput(file) {
                        var dragged = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragged = 0f },
                            onHorizontalDrag = { change, amount -> dragged += amount; change.consume() },
                            onDragEnd = { if (dragged < -80f) onDiscard() },
                        )
                    },
            ) {
                LoopingClipPlayer(file)
                if (caption != null) {
                    CaptionStickerOverlay(
                        caption = caption,
                        stageSize = stageSize,
                        selected = selected,
                        onSelect = { selected = true },
                        onChange = { sticker = it },
                        onDelete = {
                            captionText = ""
                            sticker = null
                            selected = false
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(OneDaySpace.s))

        OutlinedTextField(
            value = captionText,
            onValueChange = { captionText = it.take(40) },
            placeholder = { Text(Strings.pick("字幕", "Caption")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = OneDay.colors.surface,
                focusedContainerColor = OneDay.colors.surface,
            ),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth(),
        )

        if (rooms.isNotEmpty()) {
            Spacer(Modifier.height(OneDaySpace.s))
            RoomSendList(rooms, picked) { code ->
                picked = if (picked.contains(code)) picked - code else picked + code
            }
        }

        Spacer(Modifier.height(OneDaySpace.m))

        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(OneDaySpace.m),
        ) {
            Row(
                Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(OneDay.colors.surfaceSoft)
                    .clickable(onClick = onRetake)
                    .padding(horizontal = OneDaySpace.l),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Refresh, null, tint = OneDay.colors.brandText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                TextActionButton(Strings.pick("重拍", "Retake"), onClick = onRetake)
            }
            Box(Modifier.weight(1f)) {
                PrimaryActionButton(
                    text = Strings.pick("完成", "Done"),
                    onClick = { onKeep(caption, picked) },
                )
            }
        }
    }
}

@Composable
private fun LoopingClipPlayer(file: File) {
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
                this.player = player
            }
        },
    )
}

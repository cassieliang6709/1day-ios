package com.cassie.oneday.ui.mine

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.Ids
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.cancel
import com.cassie.oneday.i18n.captionAction
import com.cassie.oneday.i18n.close
import com.cassie.oneday.i18n.deleteDraft
import com.cassie.oneday.i18n.deleteDraftQuestion
import com.cassie.oneday.i18n.done
import com.cassie.oneday.i18n.moreLabel
import com.cassie.oneday.media.CameraStyleBaker
import com.cassie.oneday.model.Caption
import com.cassie.oneday.ui.camera.CaptionOverlayEditor
import com.cassie.oneday.ui.camera.CaptionStickerOverlay
import com.cassie.oneday.ui.theme.OneDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Ports ios/AISetlog/Views/Library/LibraryClipEditor.swift → ClipPreviewView for a draft: the tapped
// clip loops on a blurred copy of itself, its caption can be moved, added or rewritten, and the
// "…" menu deletes it. Tint and plate pickers are not ported yet.
@Composable
fun MineClipPlayer(clip: LocalClip, onDismiss: () -> Unit) {
    val library = OneDayApp.instance.library
    val file = library.file(clip)
    var captions by remember(clip.id) { mutableStateOf(Caption.fromCloud(clip.captionsJson, clip.overlayText)) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var aspect by remember(clip.id) { mutableStateOf(9f / 16f) }
    var stage by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(clip.id) { aspect = withContext(Dispatchers.IO) { uprightAspect(file.path) } ?: aspect }

    fun write(list: List<Caption>) {
        val kept = list.filter { it.text.isNotBlank() }
        captions = kept
        library.update(clip.id) { it.copy(captionsJson = Caption.cloudJson(kept), overlayText = Caption.firstText(kept)) }
    }

    fun commitCaption() {
        if (!editing) return
        editing = false
        val text = draft.trim()
        val first = captions.firstOrNull()
        write(
            when {
                first == null && text.isNotEmpty() -> listOf(Caption(Ids.upperUuid(), text))
                first == null -> emptyList()
                else -> listOf(first.copy(text = text)) + captions.drop(1)
            },
        )
    }

    Dialog(onDismissRequest = { commitCaption(); onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ClipThumbnail(file, Modifier.fillMaxSize().blur(44.dp))
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))))
                Spacer(Modifier.weight(1f))
                if (!editing) {
                    Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))))
                }
            }

            Column(
                Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    VideoBubble(Icons.Filled.Close, Strings.close) { commitCaption(); onDismiss() }
                    Spacer(Modifier.weight(1f))
                    if (editing) {
                        Text(
                            Strings.done,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = OneDay.colors.onBrand,
                            modifier = Modifier.clip(CircleShape).background(OneDay.colors.brandHorizontal)
                                .clickable(role = Role.Button) { commitCaption() }.padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    } else {
                        MoreMenu(onDelete = { askDelete = true })
                    }
                }

                Box(
                    Modifier.fillMaxWidth().weight(1f, fill = false).aspectRatio(aspect, matchHeightConstraintsFirst = false)
                        .clip(RoundedCornerShape(24.dp)).onSizeChanged { stage = it },
                ) {
                    ClipThumbnail(file, Modifier.fillMaxSize())
                    LoopingPlayer(file)
                    if (editing) {
                        CaptionOverlayEditor(draft) { draft = it }
                    } else {
                        Box(Modifier.fillMaxSize().clickable(enabled = selected, indication = null, interactionSource = null) { selected = false })
                        captions.firstOrNull()?.let { caption ->
                            CaptionStickerOverlay(
                                caption = caption,
                                stageSize = stage,
                                selected = selected,
                                onSelect = { if (selected) { draft = caption.text; editing = true } else selected = true },
                                onChange = { sticker -> write(listOf(caption.copy(sticker = sticker)) + captions.drop(1)) },
                                onDelete = { selected = false; write(captions.drop(1)) },
                            )
                        }
                    }
                }

                if (!editing) {
                    ActionButton(Icons.Filled.TextFields, Strings.captionAction) {
                        selected = false
                        draft = captions.firstOrNull()?.text.orEmpty()
                        editing = true
                    }
                }
            }
        }
    }

    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text(Strings.deleteDraftQuestion) },
            confirmButton = {
                TextButton(onClick = { askDelete = false; library.remove(clip.id); onDismiss() }) {
                    Text(Strings.deleteDraft, color = Color(0xFFFF3B30))
                }
            },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text(Strings.cancel) } },
        )
    }
}

@Composable
private fun VideoBubble(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clickable(role = Role.Button, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun MoreMenu(onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        VideoBubble(Icons.Filled.MoreHoriz, Strings.moreLabel) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(Strings.deleteDraft, color = Color(0xFFFF3B30)) },
                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Color(0xFFFF3B30)) },
                onClick = { open = false; onDelete() },
            )
        }
    }
}

// ClipPreviewView.actionButton(accented: true): the only action for a draft is the caption, so it
// carries the brand gradient.
@Composable
private fun ActionButton(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(OneDay.colors.brandHorizontal)
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = OneDay.colors.onBrand, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = OneDay.colors.onBrand, maxLines = 1)
    }
}

@Composable
private fun LoopingPlayer(file: java.io.File) {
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
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                this.player = player
            }
        },
    )
}

private fun uprightAspect(path: String): Float? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
        val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
        val r = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val (uw, uh) = CameraStyleBaker.uprightSize(w, h, r)
        if (uh > 0) uw.toFloat() / uh else null
    } catch (e: RuntimeException) {
        null
    } finally {
        retriever.release()
    }
}

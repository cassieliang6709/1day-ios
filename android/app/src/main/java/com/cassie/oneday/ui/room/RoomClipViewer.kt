package com.cassie.oneday.ui.room

import android.media.MediaMetadataRetriever
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.cassie.oneday.data.rooms.ClipThumbnails
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.chatShort
import com.cassie.oneday.i18n.close
import com.cassie.oneday.model.Caption
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.ui.camera.CaptionStickerOverlay
import com.cassie.oneday.ui.social.ChatConversation
import com.cassie.oneday.ui.social.downloadClip
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// iOS ClipDeckReview → ClipPreviewView for a room clip: blurred backdrop, close + comments bubbles,
// the clip in a rounded 24 stage with its captions, and the byline under a friend's clip.
// Comments open the room chat pinned to this moment, as iOS commentsSheet does.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomClipViewer(code: String, clip: ClipBody, myId: String, slotTitle: String?, onClose: () -> Unit) {
    val interactions by RoomRepository.interactions(code).collectAsState()
    val comments = interactions.comments.filter { it.day == clip.day && it.targetAuthorID == clip.authorID }
    val mine = clip.authorID == myId
    var showComments by remember { mutableStateOf(false) }
    val file by produceState<File?>(null, clip.id) {
        val cached = RoomRepository.clipFile(code, clip)
        value = if (cached.exists()) cached else runCatching { downloadClip("room-view", clip) }.getOrNull()
    }
    val thumb by produceState<File?>(null, file) {
        value = file?.let { f -> withContext(Dispatchers.IO) { runCatching { ClipThumbnails.ensure(f) }.getOrNull() } }
    }
    val aspect by produceState(9f / 16f, file) {
        val f = file ?: return@produceState
        measureAspect(f)?.let { value = it }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            thumb?.let {
                AsyncImage(it, null, Modifier.fillMaxSize().blur(44.dp), contentScale = ContentScale.Crop)
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))))
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))))
            }
            Column(
                Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                ViewerTopBar(slotTitle, comments.size, onClose = onClose, onComments = { showComments = true })
                Stage(file, thumb, aspect, Caption.fromCloud(clip.captionsJSON, clip.overlayText), Modifier.weight(1f))
                if (!mine) Byline(clip)
            }
        }
        if (showComments) {
            ModalBottomSheet(
                onDismissRequest = { showComments = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = OneDay.colors.surfaceSoft,
                dragHandle = null,
            ) {
                ChatConversation(code, moment = clip.day, onDone = { showComments = false })
            }
        }
    }
}

@Composable
private fun ViewerTopBar(slotTitle: String?, commentCount: Int, onClose: () -> Unit, onComments: () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        if (!slotTitle.isNullOrEmpty()) {
            Text(
                slotTitle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = OneDayType.body.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 54.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.34f)).padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
        VideoBubble(Icons.Filled.Close, Strings.close, onClose, Modifier.align(Alignment.CenterStart))
        Box(Modifier.align(Alignment.CenterEnd)) {
            VideoBubble(Icons.AutoMirrored.Filled.Chat, Strings.chatShort, onComments)
            if (commentCount > 0) {
                Text(
                    "$commentCount", color = OneDay.colors.onBrand,
                    style = OneDayType.micro.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = (-1).dp, y = 1.dp)
                        .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp).clip(CircleShape)
                        .background(OneDay.colors.brand).padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

// iOS IconBubble(overVideo:): 38 pt glass circle on dark video, 44 pt hit target.
@Composable
private fun VideoBubble(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(44.dp).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.32f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(16.dp), tint = Color.White) }
    }
}

@Composable
private fun Stage(file: File?, thumb: File?, aspect: Float, captions: List<Caption>, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = aspect < maxWidth / maxHeight)
                .clip(RoundedCornerShape(24.dp)).background(Color.Black),
        ) {
            thumb?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            file?.let { RoomVideoFrame(it, Modifier.fillMaxSize(), muted = false) }
            var stage by remember { mutableStateOf(IntSize.Zero) }
            Box(Modifier.fillMaxSize().onSizeChanged { stage = it }) {
                captions.forEach { caption ->
                    CaptionStickerOverlay(caption, stage, selected = false, onSelect = {}, onChange = {}, onDelete = {})
                }
            }
        }
    }
}

@Composable
private fun Byline(clip: ClipBody) {
    val time = Instant.ofEpochMilli(clip.recordedAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
    val shadow = Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 8f)
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            clip.authorName, color = Color.White.copy(alpha = 0.92f), modifier = Modifier.weight(1f),
            style = OneDayType.body.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, shadow = shadow),
        )
        Text(
            time, color = Color.White.copy(alpha = 0.7f),
            style = OneDayType.body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, shadow = shadow),
        )
    }
}

private suspend fun measureAspect(file: File): Float? = withContext(Dispatchers.IO) {
    runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.absolutePath)
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloatOrNull() ?: return@runCatching null
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloatOrNull() ?: return@runCatching null
            val rotation = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (w <= 0 || h <= 0) null else if (rotation % 180 == 90) h / w else w / h
        } finally {
            r.release()
        }
    }.getOrNull()
}

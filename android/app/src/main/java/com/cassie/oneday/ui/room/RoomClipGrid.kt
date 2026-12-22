package com.cassie.oneday.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cassie.oneday.i18n.roomPeekLocked
import coil3.compose.AsyncImage
import com.cassie.oneday.data.rooms.ClipThumbnails
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.model.CommentBody
import com.cassie.oneday.model.ReactionBody
import com.cassie.oneday.ui.rooms.RoomAvatar
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.sp
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val REACTION_PALETTE = listOf("\u2764\uFE0F", "\uD83D\uDE02", "\uD83E\uDD79", "\uD83D\uDC4D", "\uD83D\uDD25")

// Port of iOS RoomFrames + PersonFrame: one tile per person who has a clip that day, cover-first
// filmed-first ordering, the whole clip visible (blurred cover fills the rest of the frame).
@Composable
fun RoomClipGrid(
    code: String,
    columns: List<RoomColumn>,
    landscape: Boolean,
    myId: String,
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onFilmSelf: () -> Unit,
    reactionsFor: (ClipBody) -> List<ReactionBody>,
    latestCommentFor: (ClipBody) -> CommentBody?,
    onReact: (ClipBody, String) -> Unit,
    onPoke: (String) -> Unit,
    hasPoked: (String) -> Boolean,
    isLocked: (ClipBody) -> Boolean,
) {
    val filmedFirst = remember(columns) {
        columns.filter { it.clips.isNotEmpty() || it.isMine }
            .sortedBy { if (it.isMine) 0 else if (it.clips.isNotEmpty()) 1 else 2 }
    }
    val cellRatio = if (landscape) 4f / 3f else 3f / 4f
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (landscape || filmedFirst.size <= 1) 1 else 2),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(filmedFirst, key = { it.id }) { column ->
            PersonTile(
                code = code, column = column, ratio = cellRatio, myId = myId, signedIn = signedIn, onSignIn = onSignIn,
                onFilmSelf = onFilmSelf, reactionsFor = reactionsFor, latestCommentFor = latestCommentFor,
                onReact = onReact, onPoke = onPoke, hasPoked = hasPoked, isLocked = isLocked,
            )
        }
    }
}

@Composable
private fun PersonTile(
    code: String,
    column: RoomColumn,
    ratio: Float,
    myId: String,
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onFilmSelf: () -> Unit,
    reactionsFor: (ClipBody) -> List<ReactionBody>,
    latestCommentFor: (ClipBody) -> CommentBody?,
    onReact: (ClipBody, String) -> Unit,
    onPoke: (String) -> Unit,
    hasPoked: (String) -> Boolean,
    isLocked: (ClipBody) -> Boolean,
) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(22.dp)).background(OneDay.colors.surfaceSoft),
    ) {
        val clip = column.clips.firstOrNull()
        if (clip == null) {
            EmptyTile(column, signedIn, onSignIn, onFilmSelf, onPoke, hasPoked(column.id))
        } else if (isLocked(clip)) {
            LockedTile(code, column, clip, onFilmSelf)
        } else {
            ClipTile(code, column, clip, myId, reactionsFor, latestCommentFor, onReact, onPoke)
        }
    }
}

// Port of iOS RoomLockedFace: blurred cover plus a film-to-unlock button, never the video itself.
@Composable
private fun LockedTile(code: String, column: RoomColumn, clip: ClipBody, onFilmSelf: () -> Unit) {
    val file = remember(clip.id) { RoomRepository.clipFile(code, clip) }
    var thumb by remember(clip.id) { mutableStateOf<File?>(null) }
    LaunchedEffect(clip.id) { thumb = withContext(Dispatchers.IO) { ClipThumbnails.ensure(file) } }
    Box(
        Modifier.fillMaxSize()
            .semantics(mergeDescendants = true) { contentDescription = "${column.name}, ${Strings.roomPeekLocked}" }
            .combinedClickable(onClick = onFilmSelf),
    ) {
        thumb?.let { AsyncImage(it, null, Modifier.fillMaxSize().blur(28.dp), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Lock, null, Modifier.size(28.dp), tint = Color.White)
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(OneDay.colors.brand).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.CameraAlt, null, Modifier.size(16.dp), tint = OneDay.colors.onBrand)
                Text(Strings.roomPeekLocked, style = OneDayType.callout, color = OneDay.colors.onBrand)
            }
        }
        Text(
            column.name, style = OneDayType.caption, color = Color.White, maxLines = 1,
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
        )
    }
}

@Composable
private fun EmptyTile(
    column: RoomColumn, signedIn: Boolean, onSignIn: () -> Unit, onFilmSelf: () -> Unit,
    onPoke: (String) -> Unit, poked: Boolean,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            column.isMine -> Icon(
                Icons.Filled.CameraAlt, Strings.pick("拍今天的", "Film today"), Modifier.size(28.dp).combinedClickable(onClick = onFilmSelf),
                tint = OneDay.colors.brandText,
            )
            !signedIn -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Lock, null, tint = OneDay.colors.inkFaint)
                PillButton(Strings.pick("登录后看得到", "Sign in to see"), onSignIn)
            }
            else -> PillButton(
                if (poked) Strings.pick("已拍一拍", "Poked") else Strings.pick("拍一拍", "Poke"),
                onClick = { if (!poked) onPoke(column.id) },
                dimmed = poked,
            )
        }
    }
}

@Composable
private fun PillButton(text: String, onClick: () -> Unit, dimmed: Boolean = false) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(OneDay.colors.brand.copy(alpha = if (dimmed) 0.08f else 0.18f))
            .combinedClickable(onClick = onClick, enabled = !dimmed).padding(horizontal = 16.dp, vertical = 10.dp),
    ) { Text(text, style = OneDayType.callout, color = if (dimmed) OneDay.colors.inkSoft else OneDay.colors.brandText) }
}

@Composable
private fun ClipTile(
    code: String, column: RoomColumn, clip: ClipBody, myId: String,
    reactionsFor: (ClipBody) -> List<ReactionBody>, latestCommentFor: (ClipBody) -> CommentBody?,
    onReact: (ClipBody, String) -> Unit, onPoke: (String) -> Unit,
) {
    val file = remember(clip.id) { RoomRepository.clipFile(code, clip) }
    var thumb by remember(clip.id) { mutableStateOf<File?>(null) }
    LaunchedEffect(clip.id) { thumb = withContext(Dispatchers.IO) { ClipThumbnails.ensure(file) } }
    var showHeart by remember(clip.id) { mutableStateOf(false) }
    var menuOpen by remember(clip.id) { mutableStateOf(false) }
    LaunchedEffect(showHeart) { if (showHeart) { delay(700); showHeart = false } }

    Box(
        Modifier.fillMaxSize().combinedClickable(
            onClick = {},
            onDoubleClick = {
                if (!column.isMine) {
                    val heart = REACTION_PALETTE[0]
                    if (reactionsFor(clip).none { it.authorID == myId && it.emoji == heart }) onReact(clip, heart)
                    showHeart = true
                }
            },
            onLongClick = { if (!column.isMine) menuOpen = true },
        ),
    ) {
        thumb?.let { AsyncImage(it, null, Modifier.fillMaxSize().blur(18.dp), contentScale = ContentScale.Crop, alpha = 0.9f) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            RoomVideoFrame(file, Modifier.fillMaxSize())
        }
        if (showHeart) {
            Text(REACTION_PALETTE[0], style = OneDayType.title.copy(fontSize = 56.sp), modifier = Modifier.align(Alignment.Center))
        }
        MetaLine(column, clip, latestCommentFor(clip), Modifier.align(Alignment.BottomStart))
        ReactionBadges(reactionsFor(clip), myId, Modifier.align(Alignment.TopEnd))
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                REACTION_PALETTE.forEach { emoji ->
                    Text(emoji, style = OneDayType.title, modifier = Modifier.combinedClickable(onClick = { onReact(clip, emoji); menuOpen = false }))
                }
            }
            DropdownMenuItem(
                text = { Text(Strings.pick("拍一拍", "Poke")) },
                leadingIcon = { Icon(Icons.Filled.PanTool, null) },
                onClick = { onPoke(column.id); menuOpen = false },
            )
        }
    }
}

@Composable
private fun MetaLine(column: RoomColumn, clip: ClipBody, comment: CommentBody?, modifier: Modifier) {
    Column(modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        comment?.let { c ->
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.9f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RoomAvatar(c.authorName, null, 18.dp)
                Text(c.text, style = OneDayType.caption, color = OneDay.colors.ink, maxLines = 1)
            }
        }
        Text(metaText(column, clip), style = OneDayType.caption, color = Color.White)
    }
}

private fun metaText(column: RoomColumn, clip: ClipBody): String {
    val parts = mutableListOf(column.name)
    val zone = ZoneId.systemDefault()
    val at = Instant.ofEpochMilli(clip.recordedAt).atZone(zone)
    val today = java.time.LocalDate.now(zone)
    val time = if (at.toLocalDate() == today) at.format(DateTimeFormatter.ofPattern("HH:mm"))
    else at.format(DateTimeFormatter.ofPattern(if (Strings.isChinese) "M月d日" else "M/d")) + " " + at.format(DateTimeFormatter.ofPattern("HH:mm"))
    parts += time
    clip.overlayText?.takeIf { it.isNotBlank() }?.let { parts += it }
    return parts.joinToString(" \u00B7 ")
}

@Composable
private fun ReactionBadges(reactions: List<ReactionBody>, myId: String, modifier: Modifier) {
    val shown = remember(reactions) { reactions.sortedByDescending { it.createdAt }.take(4) }
    if (shown.isEmpty()) return
    Row(modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.forEach { r ->
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(r.emoji, style = OneDayType.subhead)
                RoomAvatar(
                    if (r.authorID == myId) null else r.authorName, null, 16.dp,
                    Modifier.align(Alignment.BottomEnd).border(1.dp, Color.White, CircleShape),
                )
            }
        }
    }
}


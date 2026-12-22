package com.cassie.oneday.ui.room

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cassie.oneday.data.rooms.ClipThumbnails
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.roomFeedFilm
import com.cassie.oneday.i18n.roomPeekLocked
import com.cassie.oneday.i18n.roomTilePoke
import com.cassie.oneday.i18n.roomTilePoked
import com.cassie.oneday.i18n.signedOutFrame
import com.cassie.oneday.i18n.youLabel
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.ui.rooms.RoomAvatar
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FrameShape = RoundedCornerShape(22.dp)
private val TextShadow = Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 6f)

// iOS PersonFrame: one rounded frame per person, paging sideways through that day's clips.
// Tap plays, double-tap hearts a friend's clip, long-press reacts or pokes.
@Composable
fun PersonFrame(code: String, column: RoomColumn, actions: RoomFrameActions, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { column.clips.size }
    var menuOpen by remember { mutableStateOf(false) }
    var pokedNow by remember { mutableStateOf(false) }
    Box(modifier.clip(FrameShape).background(OneDay.colors.surfaceSoft)) {
        if (column.clips.isEmpty()) {
            EmptyFrame(column, actions, pokedNow) { pokedNow = true }
        } else {
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { column.clips[it].id }) { page ->
                val clip = column.clips[page]
                if (actions.isLocked(clip)) {
                    LockedFace(code, clip, "${column.name} · ${clock(clip.recordedAt)}", actions.onUnlock)
                } else {
                    ClipFace(code, column, clip, actions, onScreen = pager.currentPage == page, onLongPress = { menuOpen = true })
                }
            }
            if (column.clips.size > 1) {
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    column.clips.take(8).forEachIndexed { i, _ ->
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White.copy(alpha = if (pager.currentPage == i) 1f else 0.45f)))
                    }
                }
            }
        }
        val onScreen = column.clips.getOrNull(pager.currentPage)
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (onScreen != null && !column.isMine && !actions.isLocked(onScreen)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    REACTION_PALETTE.forEach { emoji ->
                        Text(
                            emoji, style = OneDayType.title,
                            modifier = Modifier.clickable { actions.onReact(onScreen, emoji); menuOpen = false },
                        )
                    }
                }
            }
            if (!column.isMine) {
                val sent = pokedNow || actions.hasPoked(column.id)
                DropdownMenuItem(
                    text = { Text(if (sent) Strings.roomTilePoked else Strings.roomTilePoke) },
                    leadingIcon = { Icon(if (sent) Icons.Filled.Check else Icons.Filled.TouchApp, null) },
                    enabled = !sent,
                    onClick = { actions.onPoke(column.id); pokedNow = true; menuOpen = false },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClipFace(code: String, column: RoomColumn, clip: ClipBody, actions: RoomFrameActions, onScreen: Boolean, onLongPress: () -> Unit) {
    val file = remember(clip.id) { RoomRepository.clipFile(code, clip) }
    val thumb by produceState<File?>(null, clip.id) { value = withContext(Dispatchers.IO) { ClipThumbnails.ensure(file) } }
    var heartOn by remember(clip.id) { mutableStateOf(false) }
    LaunchedEffect(heartOn) { if (heartOn) { delay(700); heartOn = false } }
    val title = actions.slotTitle(clip.day)
    val meta = metaLine(clip, column.name, title)
    Box(
        Modifier.fillMaxSize()
            .semantics(mergeDescendants = true) { contentDescription = listOfNotNull(title, column.name, clip.overlayText).joinToString(", ") }
            .combinedClickable(
                onClick = { actions.onPlay(clip) },
                onDoubleClick = if (column.isMine) null else {
                    {
                        val heart = REACTION_PALETTE[0]
                        if (actions.reactionsFor(clip).none { it.authorID == actions.myId && it.emoji == heart }) actions.onReact(clip, heart)
                        heartOn = true
                    }
                },
                onLongClick = onLongPress,
            ),
    ) {
        thumb?.let {
            AsyncImage(it, null, Modifier.fillMaxSize().blur(18.dp), contentScale = ContentScale.Crop, alpha = 0.9f)
            AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        if (onScreen && file.exists()) RoomVideoFrame(file, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.35f), 0.33f to Color.Transparent,
                    0.66f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f),
                ),
            ),
        )
        AnimatedVisibility(
            heartOn, Modifier.align(Alignment.Center),
            enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), initialScale = 0.4f) + fadeIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            Text(REACTION_PALETTE[0], style = OneDayType.title.copy(fontSize = 80.sp))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            actions.latestCommentFor(clip)?.let { c ->
                Row(Modifier.widthIn(max = 260.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RoomAvatar(c.authorName, actions.avatarFor(c.authorID), 22.dp, isYou = false)
                    Text(
                        // The chip is white in both themes, so the dark-mode ink (cream) would vanish on it.
                        c.text, color = Color(0xFF2A2118), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = OneDayType.body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.9f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            Text(meta, style = OneDayType.caption.copy(shadow = TextShadow), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ReactionBadges(clip, actions, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun ReactionBadges(clip: ClipBody, actions: RoomFrameActions, modifier: Modifier) {
    val shown = actions.reactionsFor(clip).sortedByDescending { it.createdAt }.take(4)
    if (shown.isEmpty()) return
    val spoken = shown.joinToString(", ") { r -> "${if (r.authorID == actions.myId) Strings.youLabel else r.authorName} ${r.emoji}" }
    Row(modifier.padding(12.dp).semantics { contentDescription = spoken }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.forEach { r ->
            val isMe = r.authorID == actions.myId
            Box(Modifier.size(32.dp)) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center,
                ) { Text(r.emoji, style = OneDayType.body.copy(fontSize = 18.sp)) }
                RoomAvatar(
                    if (isMe) null else r.authorName, actions.avatarFor(r.authorID), 16.dp,
                    Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).border(1.dp, Color.White, CircleShape),
                    isYou = isMe,
                )
            }
        }
    }
}

// iOS RoomLockedFace: a friend's today clip stays blurred until I film today.
@Composable
private fun LockedFace(code: String, clip: ClipBody, meta: String, onUnlock: () -> Unit) {
    val file = remember(clip.id) { RoomRepository.clipFile(code, clip) }
    val thumb by produceState<File?>(null, clip.id) { value = withContext(Dispatchers.IO) { ClipThumbnails.ensure(file) } }
    Box(
        Modifier.fillMaxSize().clickable(onClick = onUnlock)
            .semantics(mergeDescendants = true) { contentDescription = "$meta, ${Strings.roomPeekLocked}" },
    ) {
        thumb?.let { AsyncImage(it, null, Modifier.fillMaxSize().blur(28.dp), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Lock, null, Modifier.size(24.dp), tint = Color.White)
            Row(
                Modifier.height(38.dp).clip(CircleShape).background(OneDay.colors.brand).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.CameraAlt, null, Modifier.size(16.dp), tint = OneDay.colors.onBrand)
                Text(Strings.roomPeekLocked, style = OneDayType.callout, color = OneDay.colors.onBrand)
            }
        }
        Text(
            meta, style = OneDayType.caption.copy(shadow = TextShadow), color = Color.White, maxLines = 1,
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
        )
    }
}

@Composable
private fun EmptyFrame(column: RoomColumn, actions: RoomFrameActions, pokedNow: Boolean, onPoked: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            column.isMine && actions.canFilm -> {
                val label = Strings.roomFeedFilm
                Box(
                    Modifier.fillMaxSize().clickable(onClick = actions.onFilm).semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.CameraAlt, null, Modifier.size(30.dp), tint = OneDay.colors.brandText) }
            }
            !column.isMine && actions.signedOut -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Lock, null, Modifier.size(26.dp), tint = OneDay.colors.inkFaint)
                Text(
                    Strings.signedOutFrame, color = Color.White,
                    style = OneDayType.body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.clip(CircleShape).background(Color.Black).clickable(onClick = actions.onSignIn)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            !column.isMine -> {
                val sent = pokedNow || actions.hasPoked(column.id)
                Row(
                    Modifier.height(44.dp).clip(CircleShape).background(OneDay.colors.brand.copy(alpha = if (sent) 0.08f else 0.18f))
                        .clickable(enabled = !sent) { actions.onPoke(column.id); onPoked() }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val tint = if (sent) OneDay.colors.inkSoft else OneDay.colors.brandText
                    Icon(if (sent) Icons.Filled.Check else Icons.Filled.TouchApp, null, Modifier.size(16.dp).alpha(0.95f), tint = tint)
                    Text(if (sent) Strings.roomTilePoked else Strings.roomTilePoke, style = OneDayType.callout, color = tint)
                }
            }
        }
    }
}

private fun clock(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

// iOS PersonFrame.metaLine: name · time (with the date on earlier days) · caption or moment.
fun metaLine(clip: ClipBody, name: String, title: String?): String {
    val at = Instant.ofEpochMilli(clip.recordedAt).atZone(ZoneId.systemDefault())
    val time = if (at.toLocalDate() == LocalDate.now()) clock(clip.recordedAt) else {
        val chinese = Strings.isChinese
        at.format(DateTimeFormatter.ofPattern(if (chinese) "M月d日" else "MMM d", if (chinese) Locale.SIMPLIFIED_CHINESE else Locale.US)) +
            " " + clock(clip.recordedAt)
    }
    val caption = clip.overlayText?.takeIf { it.isNotEmpty() } ?: title?.takeIf { it.isNotEmpty() }
    return listOfNotNull(name, time, caption).joinToString(" · ")
}

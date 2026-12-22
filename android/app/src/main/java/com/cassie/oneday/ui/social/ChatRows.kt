package com.cassie.oneday.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.chatClipEvent
import com.cassie.oneday.i18n.chatDeleting
import com.cassie.oneday.i18n.chatFailedRetry
import com.cassie.oneday.i18n.chatSending
import com.cassie.oneday.i18n.thisMoment
import com.cassie.oneday.ui.design.oneDaySoftShadow
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.cassie.oneday.data.rooms.ClipThumbnails
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.ui.rooms.RoomAvatar
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val AvatarSize = 26.dp
val OneDayLavender = Color(0xFFB3A4FF)

private fun rounded(size: Float, weight: FontWeight) = OneDayType.body.copy(fontSize = size.sp, fontWeight = weight)

// iOS timeSeparator: month, day, hour, minute in the app language.
@Composable
fun ChatTimeSeparator(millis: Long) {
    val chinese = Strings.isChinese
    val text = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(
        DateTimeFormatter.ofPattern(if (chinese) "M月d日 HH:mm" else "MMM d, HH:mm", if (chinese) Locale.SIMPLIFIED_CHINESE else Locale.US),
    )
    Text(
        text, style = rounded(11f, FontWeight.SemiBold), color = OneDay.colors.inkFaint, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
}

// iOS RoomChatConversation.bubble: the face shows only at the start of a run, the name only when
// it's needed to tell people apart, and my last pending message says "Sending…".
@Composable
fun ChatBubble(
    entry: ChatEntry,
    mine: Boolean,
    namesAuthor: Boolean,
    startsRun: Boolean,
    isMyLatest: Boolean,
    deleting: Boolean,
    avatarFile: File?,
    quoteLabel: (Int) -> String,
    onOpenMoment: ((Int) -> Unit)?,
    onLongPress: () -> Unit,
    onRetry: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (mine) {
            Spacer(Modifier.weight(1f).width(40.dp))
        } else {
            Box(Modifier.padding(top = if (namesAuthor) 19.dp else 0.dp).size(AvatarSize)) {
                if (startsRun) RoomAvatar(entry.message.authorName, avatarFile, AvatarSize)
            }
        }
        Column(
            Modifier.weight(1f, fill = false),
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (namesAuthor) {
                Text(
                    entry.message.authorName, style = rounded(11.5f, FontWeight.Bold),
                    color = identityTint(entry.message.authorName),
                )
            }
            val shape = RoundedCornerShape(
                topStart = 17.dp, topEnd = 17.dp,
                bottomStart = if (mine) 17.dp else 5.dp, bottomEnd = if (mine) 5.dp else 17.dp,
            )
            val surface = if (mine) Modifier.clip(shape).background(OneDay.colors.brandHorizontal)
            else Modifier.oneDaySoftShadow(shape, 0.5f).clip(shape).background(OneDay.colors.surface)
                .border(1.dp, OneDay.colors.hairline, shape)
            Column(
                surface
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        enabled = mine && entry.delivery == ChatDelivery.SENT && !deleting,
                        onClick = {}, onLongClick = onLongPress,
                    )
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                entry.message.moment?.let { day -> Quote(quoteLabel(day), mine, onOpenMoment?.let { { it(day) } }) }
                SelectionContainer {
                    Text(
                        entry.message.text, style = rounded(15f, FontWeight.Medium),
                        color = if (mine) OneDay.colors.onBrand else OneDay.colors.ink,
                    )
                }
            }
            if (mine) DeliveryLine(entry, isMyLatest, deleting, onRetry)
        }
        if (!mine) Spacer(Modifier.weight(1f).width(40.dp))
    }
}

@Composable
private fun DeliveryLine(entry: ChatEntry, isMyLatest: Boolean, deleting: Boolean, onRetry: () -> Unit) {
    val style = rounded(10.5f, FontWeight.SemiBold)
    when {
        deleting -> Text(Strings.chatDeleting, style = style, color = OneDay.colors.inkFaint)
        entry.delivery == ChatDelivery.SENDING && isMyLatest ->
            Text(Strings.chatSending, style = style, color = OneDay.colors.inkFaint)
        entry.delivery == ChatDelivery.FAILED -> Text(
            Strings.chatFailedRetry, style = style, color = OneDay.colors.inkFaint,
            modifier = Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onRetry).padding(vertical = 14.dp),
        )
    }
}

@Composable
private fun Quote(label: String, mine: Boolean, onOpen: (() -> Unit)?) {
    val rule = if (mine) Color.White.copy(alpha = 0.55f) else OneDayLavender
    val ink = if (mine) Color.White.copy(alpha = 0.9f) else OneDay.colors.inkSoft
    Row(
        Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(2.5.dp).fillMaxHeight().clip(CircleShape).background(rule))
        Spacer(Modifier.width(7.dp))
        Text(label, style = rounded(11.5f, FontWeight.Bold), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onOpen != null) {
            Spacer(Modifier.width(5.dp))
            Icon(Icons.AutoMirrored.Filled.CallMade, null, Modifier.size(10.dp), tint = ink)
        }
    }
}

// iOS clipRow: "Alex filmed a clip · moment" over a 116×154 scrimmed thumbnail with a big clock.
@Composable
fun ChatClipRow(code: String, event: ClipEventUi, onOpen: () -> Unit) {
    val mine = event.isMine
    // iOS ClipTile reads the room's own cached video, so the chat reuses the room page's cover
    // instead of downloading every clip a second time.
    val cover by produceState<File?>(initialValue = null, event.clip.id) {
        value = withContext(Dispatchers.IO) {
            val cached = RoomRepository.clipFile(code, event.clip).takeIf { it.exists() }
            val video = cached ?: runCatching { downloadClip("chat", event.clip) }.getOrNull()
            video?.let { runCatching { ClipThumbnails.ensure(it) }.getOrNull() }
        }
    }
    val label = Strings.chatClipEvent(event.displayName, event.momentTitle)
    val clock = formatClock(event.clip.recordedAt)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (mine) Spacer(Modifier.weight(1f).width(40.dp)) else AvatarDot(event.displayName, AvatarSize)
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                label, style = rounded(12f, FontWeight.Bold), maxLines = 2,
                color = if (mine) OneDay.colors.inkSoft else identityTint(event.displayName),
                textAlign = if (mine) TextAlign.End else TextAlign.Start,
            )
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier.size(116.dp, 154.dp).clip(shape).border(1.dp, OneDay.colors.hairline, shape)
                    .clickable(onClick = onOpen).semantics { contentDescription = "$label, $clock" },
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    cover?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
                val shadow = Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 6f)
                Icon(
                    Icons.Filled.PlayArrow, null, tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.Center).size(28.dp),
                )
                Text(
                    clock, color = Color.White, style = rounded(20f, FontWeight.ExtraBold).copy(shadow = shadow),
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                )
            }
        }
        if (!mine) Spacer(Modifier.weight(1f).width(40.dp))
    }
}

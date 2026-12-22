package com.cassie.oneday.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType

private val AvatarSize = 26.dp

@Composable
fun ChatBubble(
    entry: ChatEntry, mine: Boolean, deleting: Boolean, momentTitles: String?,
    onLongPress: () -> Unit, onRetry: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        if (mine) Spacer(Modifier.width(40.dp))
        if (!mine) {
            AvatarDot(entry.message.authorName, AvatarSize, Modifier.padding(end = OneDaySpace.s))
        }
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            if (!mine) {
                Text(
                    entry.message.authorName, style = OneDayType.caption, color = identityTint(entry.message.authorName),
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            val shape = RoundedCornerShape(
                topStart = 17.dp, topEnd = 17.dp,
                bottomStart = if (mine) 17.dp else 5.dp, bottomEnd = if (mine) 5.dp else 17.dp,
            )
            val interaction = remember { MutableInteractionSource() }
            Column(
                Modifier
                    .clip(shape)
                    .background(if (mine) OneDay.colors.brandHorizontal else SolidColor(OneDay.colors.surface))
                    .combinedClickable(
                        interactionSource = interaction, indication = null,
                        enabled = mine && entry.delivery == ChatDelivery.SENT && !deleting,
                        onClick = {}, onLongClick = onLongPress,
                    )
                    .padding(horizontal = 13.dp, vertical = 10.dp),
            ) {
                entry.message.moment?.let { day ->
                    Text(
                        momentTitle(momentTitles, day) ?: Strings.pick("这个瞬间", "This moment"),
                        style = OneDayType.caption,
                        color = if (mine) Color.White.copy(alpha = 0.9f) else OneDay.colors.inkSoft,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Text(entry.message.text, style = OneDayType.body, color = if (mine) OneDay.colors.onBrand else OneDay.colors.ink)
            }
            if (mine) {
                val label = when {
                    deleting -> Strings.pick("正在删除", "Deleting")
                    entry.delivery == ChatDelivery.SENDING -> Strings.pick("发送中", "Sending")
                    entry.delivery == ChatDelivery.FAILED -> Strings.pick("发送失败 · 重试", "Failed · Retry")
                    else -> null
                }
                label?.let { text ->
                    val base = Modifier.padding(top = 2.dp)
                    Text(
                        text, style = OneDayType.micro, color = OneDay.colors.inkFaint,
                        modifier = if (entry.delivery == ChatDelivery.FAILED) base.clickable(onClick = onRetry) else base,
                    )
                }
            }
        }
        if (!mine) Spacer(Modifier.width(40.dp))
    }
}

@Composable
fun ChatClipRow(event: ClipEventUi, onOpen: () -> Unit) {
    val mine = event.isMine
    val file by produceState<java.io.File?>(initialValue = null, event.clip.id) {
        value = runCatching { downloadClip("chat", event.clip) }.getOrNull()
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        if (mine) Spacer(Modifier.width(40.dp))
        if (!mine) AvatarDot(event.displayName, AvatarSize, Modifier.padding(end = OneDaySpace.s))
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            val label = if (event.momentTitle.isNullOrEmpty()) {
                Strings.pick("${event.displayName} 拍了一段", "${event.displayName} filmed a clip")
            } else {
                Strings.pick("${event.displayName} 拍了一段 · ${event.momentTitle}", "${event.displayName} filmed a clip · ${event.momentTitle}")
            }
            Text(
                label, style = OneDayType.caption,
                color = if (mine) OneDay.colors.inkSoft else identityTint(event.displayName),
                modifier = Modifier.padding(bottom = OneDaySpace.xs),
            )
            Box(
                Modifier.size(116.dp, 154.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpen),
            ) {
                ClipThumbnail(file, Modifier.fillMaxWidth())
                Icon(
                    Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.Center).size(28.dp),
                )
                Text(
                    formatClock(event.clip.recordedAt), style = OneDayType.subhead, color = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(OneDaySpace.s),
                )
            }
        }
        if (!mine) Spacer(Modifier.width(40.dp))
    }
}

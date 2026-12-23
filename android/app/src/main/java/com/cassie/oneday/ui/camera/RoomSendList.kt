package com.cassie.oneday.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.theme.OneDay
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

// Ports ios/AISetlog/Views/Record/RoomSendList.swift: a short list of my rooms, tapped to tick which
// ones should receive the clip I just kept.
@Composable
fun RoomSendList(rooms: List<RoomBody>, picked: Set<String>, onToggle: (String) -> Unit) {
    if (rooms.isEmpty()) return
    val c = OneDay.colors
    LazyColumn(Modifier.heightIn(max = (rooms.size.coerceAtMost(3) * 50).dp)) {
        items(rooms, key = { it.code }) { room ->
            val on = picked.contains(room.code)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(CircleShape)
                    .background(c.surface)
                    .clickable { onToggle(room.code) }
                    .padding(horizontal = 14.dp)
                    .heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (on) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    null,
                    tint = if (on) c.brand else c.inkFaint,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    room.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

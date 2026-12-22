package com.cassie.oneday.ui.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import java.io.File

// Mirrors iOS Identity.tint(for:): a deterministic color per name so the same person always
// gets the same avatar background across screens.
private val tintPalette = listOf(
    Color(0xFFE08A3E), Color(0xFF3E8FE0), Color(0xFF4FAE6B), Color(0xFFC75C9A),
    Color(0xFF9A6CE0), Color(0xFFE05C5C), Color(0xFF3EB3B0), Color(0xFFB08C3E),
)

private fun tintFor(name: String?): Color {
    val key = name?.takeIf { it.isNotBlank() } ?: return Color(0xFFB7B0A3)
    return tintPalette[(key.hashCode().and(Int.MAX_VALUE)) % tintPalette.size]
}

private fun initialOf(name: String?): String = name?.trim()?.firstOrNull()?.toString()?.uppercase() ?: ""

@Composable
fun RoomAvatar(name: String?, avatarFile: File?, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape)
            .background(if (avatarFile != null) Color.White else tintFor(name))
            .border(size * 0.06f, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarFile != null && avatarFile.exists()) {
            AsyncImage(model = avatarFile, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(CircleShape))
        } else if (name?.isNotBlank() == true) {
            Text(initialOf(name), style = OneDayType.callout.copy(fontSize = (size.value * 0.4f).coerceAtLeast(10f).sp), color = Color.White)
        }
    }
}

@Composable
fun RoomAvatarCluster(members: List<Pair<String, String>>, avatarFiles: Map<String, File?>, size: Dp = 22.dp, modifier: Modifier = Modifier, maxShown: Int = 3) {
    val shown = members.take(maxShown)
    Row(modifier) {
        shown.forEachIndexed { index, (id, name) ->
            RoomAvatar(name, avatarFiles[id], size, Modifier.offset(x = (-index * size.value * 0.35f).dp).border(1.dp, OneDay.colors.surface, CircleShape))
        }
    }
}

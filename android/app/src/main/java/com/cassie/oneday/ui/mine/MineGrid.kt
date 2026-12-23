package com.cassie.oneday.ui.mine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.i18n.Strings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.libraryDeselectDay
import com.cassie.oneday.i18n.libraryFilmToday
import com.cassie.oneday.i18n.librarySelectDay
import com.cassie.oneday.i18n.mineTodayHeader
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// LazyVerticalGrid inside a scrolling column fights nested-scroll; a day never has enough clips to need
// its own virtualization, so rows of three match LibrarySection's fixed 3-column LazyVGrid.
@Composable
fun ClipGrid(
    clips: List<LocalClip>, isSelecting: Boolean, picked: List<String>, onTap: (LocalClip) -> Unit,
    onFilmToday: (() -> Unit)?, modifier: Modifier = Modifier,
) {
    val cells: List<LocalClip?> = if (clips.isEmpty() && onFilmToday != null && !isSelecting) listOf(null) else clips
    Column(modifier, verticalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
        cells.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
                row.forEach { clip ->
                    val cell = Modifier.weight(1f).aspectRatio(3f / 4f)
                    if (clip == null) {
                        FilmTodayTile(cell) { onFilmToday?.invoke() }
                    } else {
                        val order = picked.indexOf(clip.id).takeIf { it >= 0 }
                        ClipCell(clip, order, isSelecting, cell.clickable { onTap(clip) })
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// Ports ClipTile(bedsInsteadOfCrops) + ClipTileLabel + LibrarySection.pickMark.
@Composable
private fun ClipCell(clip: LocalClip, order: Int?, isSelecting: Boolean, modifier: Modifier) {
    val c = OneDay.colors
    val shape = RoundedCornerShape(OneDayRadius.tile)
    Box(modifier.clip(shape)) {
        ClipThumbnail(OneDayApp.instance.library.file(clip), Modifier.fillMaxSize(), beds = true)
        Box(
            Modifier.fillMaxSize().border(
                if (order != null) 3.dp else 1.dp,
                if (order != null) c.brand else c.hairline,
                shape,
            ),
        )
        Text(
            clockTime(clip.recordedAt),
            style = OneDayType.micro.copy(shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 4f)),
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(OneDaySpace.s),
        )
        if (isSelecting) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape)
                    .background(if (order != null) c.brand else Color.Black.copy(alpha = 0.25f))
                    .border(BorderStroke(1.5.dp, Color.White), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (order != null) Text("${order + 1}", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
        }
    }
}

@Composable
private fun FilmTodayTile(modifier: Modifier, onClick: () -> Unit) {
    val c = OneDay.colors
    Column(
        modifier.clip(RoundedCornerShape(OneDayRadius.tile)).background(c.brand.copy(alpha = 0.18f)).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(OneDaySpace.xs, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.CameraAlt, null, tint = c.brandText, modifier = Modifier.size(20.dp))
        Text(Strings.libraryFilmToday, style = OneDayType.caption, color = c.brandText)
    }
}

@Composable
fun DayGroupHeader(group: DayGroup, isSelecting: Boolean, picked: List<String>, onToggleDay: (List<String>) -> Unit) {
    val today = group.day == LocalDate.now()
    Row(Modifier.padding(bottom = OneDaySpace.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OneDaySpace.s)) {
        Text(if (today) Strings.mineTodayHeader else dayTitle(group.day), style = OneDayType.headline, color = OneDay.colors.ink)
        if (today) {
            MoodTodayBadge()
        } else {
            val millis = group.day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            PastDayMood(millis)
        }
        Spacer(Modifier.weight(1f))
        if (isSelecting && group.clips.isNotEmpty()) {
            val ids = group.clips.map { it.id }
            val allPicked = ids.all { picked.contains(it) }
            Box(
                Modifier.heightIn(min = 44.dp).clickable {
                    onToggleDay(if (allPicked) picked - ids.toSet() else picked + ids.filterNot { it in picked })
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (allPicked) Strings.libraryDeselectDay else Strings.librarySelectDay,
                    style = OneDayType.callout, color = OneDay.colors.brandText,
                )
            }
        }
    }
}

@Composable
private fun PastDayMood(dayMillis: Long) {
    val entries by MoodHolder.store.entries.collectAsState()
    val entry = entries[dayKey(dayMillis)] ?: return
    androidx.compose.foundation.Image(
        painterResource(moodDrawable(entry.mood)), moodLabel(entry.mood),
        Modifier.size(20.dp),
    )
}

private fun dayTitle(day: LocalDate): String {
    val locale = if (Strings.isChinese) Locale.SIMPLIFIED_CHINESE else Locale.US
    val pattern = if (Strings.isChinese) "M月d日 EEE" else "MMM d EEE"
    return day.format(DateTimeFormatter.ofPattern(pattern, locale))
}

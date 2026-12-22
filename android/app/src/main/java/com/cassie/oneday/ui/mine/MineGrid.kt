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
import com.cassie.oneday.ui.design.ClipTileFrame
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// LazyVerticalGrid inside a scrolling column fights nested-scroll; a day never has enough clips to need
// its own virtualization, so three-wide rows are simpler and match LibrarySection's fixed 3-column grid.
@Composable
fun ClipGridRow(
    clips: List<LocalClip>, isSelecting: Boolean, picked: List<String>, onTap: (LocalClip) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
        clips.forEach { clip ->
            val order = picked.indexOf(clip.id).takeIf { it >= 0 }
            ClipTileFrame(Modifier.weight(1f).clickable { onTap(clip) }, selectedIndex = if (isSelecting) order else null) {
                Box(Modifier.fillMaxSize()) {
                    ClipThumbnail(OneDayApp.instance.library.file(clip), Modifier.fillMaxSize())
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(OneDaySpace.xs)
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) { Text(clockTime(clip.recordedAt), style = OneDayType.micro, color = Color.White) }
                    // ClipTileFrame (shared) only draws the brand-border + numbered badge for a picked tile;
                    // the unpicked-while-selecting hollow ring is this screen's own state, drawn here instead.
                    if (isSelecting && order == null) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape)
                                .border(BorderStroke(1.5.dp, Color.White), CircleShape),
                        )
                    }
                }
            }
        }
        repeat(3 - clips.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
fun DayGroupHeader(group: DayGroup, isSelecting: Boolean, picked: List<String>, onToggleDay: (List<String>) -> Unit) {
    val today = group.day == LocalDate.now()
    Row(Modifier.padding(bottom = OneDaySpace.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OneDaySpace.s)) {
        Text(if (today) Strings.pick("今天", "Today") else dayTitle(group.day), style = OneDayType.headline, color = OneDay.colors.ink)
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
            Text(
                if (allPicked) Strings.pick("取消全选", "Deselect all") else Strings.pick("全选", "Select all"),
                style = OneDayType.callout, color = OneDay.colors.brandText,
                modifier = Modifier.clickable {
                    onToggleDay(if (allPicked) picked - ids.toSet() else (picked + ids).distinct())
                }.padding(vertical = 10.dp),
            )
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

package com.cassie.oneday.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

// Port of iOS RoomDateStrip: one row of 7 weekdays, or the whole month when expanded. Today is
// always tappable; a past day is only tappable if someone filmed on it; swiping never reaches
// into the future.
@Composable
fun RoomDateStrip(
    selected: LocalDate,
    anchor: LocalDate,
    expanded: Boolean,
    hasClips: (LocalDate) -> Boolean,
    onSelect: (LocalDate) -> Unit,
    onAnchorChange: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val locale = if (Strings.isChinese) Locale.CHINA else Locale.US
    // iOS uses Calendar.current.firstWeekday: Sunday in the US, Monday in China.
    val firstDay = java.time.temporal.WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val weekStart = anchor.with(java.time.temporal.TemporalAdjusters.previousOrSame(firstDay))
    val cells: List<LocalDate?> = if (expanded) {
        val monthStart = anchor.withDayOfMonth(1)
        val lead = (monthStart.dayOfWeek.value - firstDay.value + 7) % 7
        List(lead) { null } + (0 until monthStart.lengthOfMonth()).map { monthStart.plusDays(it.toLong()) }
    } else {
        (0..6).map { weekStart.plusDays(it.toLong()) }
    }

    var dragTotal by remember { mutableStateOf(0f) }
    Column(
        Modifier.fillMaxWidth().pointerInput(expanded, anchor) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val step = if (dragTotal < 0) 1L else -1L
                    if (kotlin.math.abs(dragTotal) > 60f) {
                        val next = if (expanded) anchor.plusMonths(step) else anchor.plusWeeks(step)
                        val periodStart = if (expanded) next.withDayOfMonth(1)
                        else next.with(java.time.temporal.TemporalAdjusters.previousOrSame(firstDay))
                        if (!periodStart.isAfter(today)) onAnchorChange(next)
                    }
                    dragTotal = 0f
                },
                onHorizontalDrag = { change, amount -> dragTotal += amount; change.consume() },
            )
        },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (0..6).forEach { i ->
                val label = weekStart.plusDays(i.toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(label, style = OneDayType.micro, color = OneDay.colors.inkFaint)
                }
            }
        }
        cells.chunked(7).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (row + List(7 - row.size) { null }).forEach { day ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day == null) {
                            Box(Modifier.size(1.dp))
                        } else {
                            val enabled = day == today || (hasClips(day) && day.isBefore(today))
                            DayCell(
                                day = day, isSelected = day == selected, isToday = day == today,
                                filmed = hasClips(day), enabled = enabled,
                                onClick = { onSelect(day); onAnchorChange(day) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, isSelected: Boolean, isToday: Boolean, filmed: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = OneDay.colors
    val numberColor = when {
        isSelected -> c.onBrand
        isToday -> c.brandText
        enabled -> c.ink
        else -> c.inkFaint
    }
    Column(
        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) c.brand else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("${day.dayOfMonth}", style = OneDayType.subhead.copy(fontWeight = FontWeight.ExtraBold), color = numberColor)
        Box(
            Modifier.size(5.dp).alpha(if (filmed) 1f else 0f).clip(RoundedCornerShape(50))
                .background(if (isSelected) c.onBrand else c.brandText),
        )
    }
}

fun monthLabel(anchor: LocalDate): String {
    val locale = if (Strings.isChinese) Locale.CHINA else Locale.US
    val pattern = when {
        anchor.year == LocalDate.now().year -> if (Strings.isChinese) "M月" else "MMM"
        Strings.isChinese -> "y年M月"
        else -> "MMM y"
    }
    return anchor.format(java.time.format.DateTimeFormatter.ofPattern(pattern, locale))
}

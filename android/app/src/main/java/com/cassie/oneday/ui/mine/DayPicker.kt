package com.cassie.oneday.ui.mine

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.Mood
import com.cassie.oneday.ui.design.IconBubble
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

// Leading nulls pad the first week so day 1 lands under its weekday.
fun monthCells(month: YearMonth, firstDay: DayOfWeek): List<LocalDate?> {
    val lead = (month.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
    return List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPickerSheet(
    selected: LocalDate, hasSomething: (LocalDate) -> Boolean, mood: (LocalDate) -> Mood?,
    onPick: (LocalDate) -> Unit, onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OneDay.colors.surface,
    ) {
        DayPicker(selected, LocalDate.now(), hasSomething, mood, onPick)
    }
}

// Ports ios/AISetlog/Views/Plans/DayStrip.swift (DayPickerSheet): month pager, weekday row, a
// 7-column grid where filmed days get a dot and days with a mood show its face.
@Composable
fun DayPicker(
    selected: LocalDate, today: LocalDate, hasSomething: (LocalDate) -> Boolean, mood: (LocalDate) -> Mood?,
    onPick: (LocalDate) -> Unit,
) {
    val c = OneDay.colors
    val locale = if (Strings.isChinese) Locale.SIMPLIFIED_CHINESE else Locale.US
    val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    val weekdays = (0L until 7L).map { firstDay.plus(it).getDisplayName(TextStyle.NARROW_STANDALONE, locale) }
    val monthTitle = month.format(DateTimeFormatter.ofPattern(if (Strings.isChinese) "y年M月" else "MMMM y", locale))

    Column(
        Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl).padding(bottom = OneDaySpace.xl),
        verticalArrangement = Arrangement.spacedBy(OneDaySpace.m),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(Icons.AutoMirrored.Filled.KeyboardArrowLeft, Strings.pick("上个月", "Previous month"), { month = month.minusMonths(1) })
            Text(monthTitle, style = OneDayType.headline, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconBubble(Icons.AutoMirrored.Filled.KeyboardArrowRight, Strings.pick("下个月", "Next month"), { month = month.plusMonths(1) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
            weekdays.forEach {
                Text(it, style = OneDayType.caption, color = c.inkFaint, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        monthCells(month, firstDay).chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
                week.forEach { day ->
                    Box(Modifier.weight(1f)) {
                        if (day != null) {
                            DayCell(day, day == selected, day == today, hasSomething(day), if (day > today) null else mood(day)) { onPick(day) }
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, isSelected: Boolean, isToday: Boolean, hasClips: Boolean, mood: Mood?, onClick: () -> Unit) {
    val c = OneDay.colors
    val numberColor = when {
        isSelected -> c.onBrand
        isToday -> c.brandText
        else -> c.ink
    }
    Column(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp)
            .background(if (isSelected) c.brand else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(OneDayRadius.chip))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = isSelected }
            .padding(vertical = OneDaySpace.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text("${day.dayOfMonth}", fontSize = 15.sp, fontWeight = FontWeight.Black, color = numberColor)
        Box(Modifier.height(18.dp), contentAlignment = Alignment.Center) {
            if (mood != null) {
                Image(painterResource(moodDrawable(mood)), moodLabel(mood), Modifier.size(18.dp))
            } else if (hasClips) {
                Box(Modifier.size(5.dp).background(if (isSelected) c.onBrand else c.brand, CircleShape))
            }
        }
    }
}

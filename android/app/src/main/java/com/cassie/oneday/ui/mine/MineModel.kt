package com.cassie.oneday.ui.mine

import com.cassie.oneday.data.LocalClip
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Mirrors iOS LibrarySection.dayGroups: newest day first, today always present even when empty.
data class DayGroup(val day: LocalDate, val clips: List<LocalClip>)

fun LocalClip.day(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(recordedAt).atZone(zone).toLocalDate()

fun groupByDay(clips: List<LocalClip>, zone: ZoneId = ZoneId.systemDefault()): List<DayGroup> {
    val today = LocalDate.now(zone)
    val groups = clips.groupBy { it.day(zone) }
        .map { (day, list) -> DayGroup(day, list.sortedBy { it.recordedAt }) }
        .sortedByDescending { it.day }
        .toMutableList()
    if (groups.none { it.day == today }) groups.add(0, DayGroup(today, emptyList()))
    return groups
}

fun clockTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val t = Instant.ofEpochMilli(millis).atZone(zone)
    return "%02d:%02d".format(t.hour, t.minute)
}

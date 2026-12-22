package com.cassie.oneday.ui.room

import com.cassie.oneday.model.ClipBody
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Port of iOS RoomPeek: a friend's clip from today stays locked until I film today too, so nobody
// can watch without contributing. Today and the zone come in as parameters so the rule is testable.
class RoomPeek(clips: List<ClipBody>, private val myId: String, private val today: LocalDate, private val zone: ZoneId) {
    val iFilmedToday: Boolean = clips.any { it.authorID == myId && isToday(it) }

    fun isLocked(clip: ClipBody): Boolean = !iFilmedToday && clip.authorID != myId && isToday(clip)

    fun visible(clips: List<ClipBody>): List<ClipBody> = clips.filterNot(::isLocked)

    private fun isToday(clip: ClipBody): Boolean =
        Instant.ofEpochMilli(clip.recordedAt).atZone(zone).toLocalDate() == today
}

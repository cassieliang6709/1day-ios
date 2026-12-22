package com.cassie.oneday.ui.room

import com.cassie.oneday.model.ClipBody
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomPeekTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 22)
    private val me = "me"

    private fun clip(id: String, author: String, day: LocalDate) = ClipBody(
        id = id, day = 1, authorID = author, authorName = author,
        recordedAt = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), videoKey = id,
    )

    @Test
    fun friendsTodayClipIsLockedUntilIFilmToday() {
        val friendToday = clip("f", "friend", today)
        val peek = RoomPeek(listOf(friendToday), me, today, zone)
        assertTrue(peek.isLocked(friendToday))
        assertEquals(emptyList<ClipBody>(), peek.visible(listOf(friendToday)))
    }

    @Test
    fun filmingTodayUnlocksFriendsClips() {
        val friendToday = clip("f", "friend", today)
        val peek = RoomPeek(listOf(friendToday, clip("m", me, today)), me, today, zone)
        assertFalse(peek.isLocked(friendToday))
    }

    @Test
    fun olderClipsAndMyOwnStayOpen() {
        val friendYesterday = clip("f", "friend", today.minusDays(1))
        val mineYesterday = clip("m", me, today.minusDays(1))
        val peek = RoomPeek(listOf(friendYesterday, mineYesterday), me, today, zone)
        assertFalse(peek.iFilmedToday)
        assertFalse(peek.isLocked(friendYesterday))
        assertFalse(peek.isLocked(mineYesterday))
    }

    @Test
    fun lockUsesLocalDayNotUtc() {
        val lateTonight = ClipBody(
            id = "f", day = 1, authorID = "friend", authorName = "friend",
            recordedAt = today.atTime(23, 30).atZone(zone).toInstant().toEpochMilli(), videoKey = "f",
        )
        assertTrue(RoomPeek(listOf(lateTonight), me, today, zone).isLocked(lateTonight))
    }
}

package com.cassie.oneday.data.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Fails if a rename made on another phone (newer roomTitleAt) loses to an older one, or if a member
// who never renamed blanks out the title.
class RoomTitleTest {
    @Test
    fun newestRenameWins() {
        val members = listOf(
            MemberInfo("a", "A", roomTitle = "Old", roomTitleAtMillis = 100),
            MemberInfo("b", "B", roomTitle = "New", roomTitleAtMillis = 200),
            MemberInfo("c", "C"),
        )
        assertEquals("New", latestRoomTitle(members))
    }

    @Test
    fun nobodyRenamedMeansKeepTheRoomTitle() {
        assertNull(latestRoomTitle(listOf(MemberInfo("a", "A"), MemberInfo("b", "B", roomTitle = " ", roomTitleAtMillis = 5))))
    }
}

package com.cassie.oneday.data.rooms

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomPendingWritesTest {
    private fun store() = RoomPendingWrites(
        RuntimeEnvironment.getApplication().getSharedPreferences("pending-test", Context.MODE_PRIVATE),
    )

    @Test
    fun anOlderUploadFinishingDoesNotDropANewerRename() {
        val first = PendingTitle("早餐", 1L)
        val second = PendingTitle("一周早餐", 2L)
        store().setTitle("me", "ROOM", first)
        store().setTitle("me", "ROOM", second)
        store().clearTitleIf("me", "ROOM", first)
        assertEquals(second, store().title("me", "ROOM"))
        store().clearTitleIf("me", "ROOM", second)
        assertNull(store().title("me", "ROOM"))
    }

    @Test
    fun aLeftRoomStaysHiddenAfterTheServerDeleteUntilIRejoin() {
        store().markLeft("me", "ROOM")
        store().markDeleted("me", "ROOM")
        assertEquals(setOf("ROOM"), store().left("me"))
        assertEquals(emptySet<String>(), store().undeleted("me"))
        store().rejoined("me", "ROOM")
        assertEquals(emptySet<String>(), store().left("me"))
    }

    @Test
    fun anotherAccountOnThePhoneDoesNotInheritLeftRoomsOrTitles() {
        store().markLeft("me", "ROOM")
        store().setTitle("me", "ROOM", PendingTitle("早餐", 1L))
        assertEquals(emptySet<String>(), store().left("friend"))
        assertEquals(emptySet<String>(), store().undeleted("friend"))
        assertNull(store().title("friend", "ROOM"))
    }
}

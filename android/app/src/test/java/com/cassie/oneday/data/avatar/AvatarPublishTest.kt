package com.cassie.oneday.data.avatar

import org.junit.Assert.assertEquals
import org.junit.Test

class AvatarPublishTest {
    @Test
    fun noAvatarMeansNothingToUpload() {
        assertEquals(emptyList<String>(), AvatarPublish.roomsNeedingUpload(listOf("A"), null) { null })
    }

    @Test
    fun onlyRoomsWithoutTheCurrentVersionGetIt() {
        val published = mapOf("A" to 5L, "B" to 3L)
        assertEquals(listOf("B", "C"), AvatarPublish.roomsNeedingUpload(listOf("A", "B", "C"), 5L) { published[it] })
    }
}

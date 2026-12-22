package com.cassie.oneday.api

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodPageTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun unreadableRowIsDroppedAndTheRestOfThePageSurvives() {
        val body = """
            {"entries":[
              {"day":"2026-12-21","mood":"happy","note":"","updatedAt":1},
              {"day":"2026-12-22","mood":"calm"},
              {"day":"2026-12-23","mood":"sad","note":"x","updatedAt":3}
            ],"cursor":9,"more":true}
        """.trimIndent()
        val page = json.decodeFromString(RoomApi.MoodPage.serializer(), body)
        assertEquals(listOf("2026-12-21", "2026-12-23"), page.entries.map { it.day })
        assertEquals(9L, page.cursor)
        assertEquals(true, page.more)
    }
}

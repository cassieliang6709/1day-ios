package com.cassie.oneday.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class IdsTest {
    // Fails if Apple ids keep the "apple:" prefix: the Worker rejects every write as forbidden.
    @Test fun authorIdStripsOnlyApplePrefix() {
        assertEquals("001234.abcd", Ids.authorId("apple:001234.abcd"))
        assertEquals("google:42", Ids.authorId("google:42"))
    }

    // Fails if multi-scalar emoji are encoded as UTF-16 units instead of code points (Worker reactionId).
    @Test fun reactionIdUsesDecimalCodePoints() {
        assertEquals("ABC123_t_day3_me_10084-65039", Ids.reaction("ABC123", "t", "me", 3, "❤️"))
        assertEquals("ABC123_t_day1_me_128514", Ids.reaction("ABC123", "t", "me", 1, "😂"))
    }

    @Test fun clipIdMatchesWorkerFormat() {
        assertEquals("ABC123_google:1_day2", Ids.clip("ABC123", "google:1", 2))
        assertEquals("ABC123_google:1_day2_X", Ids.clip("ABC123", "google:1", 2, "X"))
    }

    // Fails if day is computed in UTC instead of the phone's zone: late-evening clips land on the wrong day.
    @Test fun dayIndexFollowsLocalCalendar() {
        val zone = ZoneId.of("Asia/Shanghai")
        val start = Instant.parse("2026-12-20T15:30:00Z").toEpochMilli() // 23:30 on the 20th in Shanghai
        assertEquals(1, Ids.dayIndex(start, Instant.parse("2026-12-20T15:59:00Z"), zone))
        assertEquals(2, Ids.dayIndex(start, Instant.parse("2026-12-20T16:01:00Z"), zone))
    }

    @Test fun inviteNormalisationRejectsAmbiguousLetters() {
        assertEquals("ABC234", Ids.normalizeInvite(" abc-234 "))
        assertNull(Ids.normalizeInvite("ABCD0O"))
    }
}

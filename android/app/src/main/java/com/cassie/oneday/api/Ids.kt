package com.cassie.oneday.api

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.random.Random

object Ids {
    fun authorId(userId: String) = if (userId.startsWith("apple:")) userId.removePrefix("apple:") else userId

    fun upperUuid(): String = UUID.randomUUID().toString().uppercase()

    fun clip(code: String, authorId: String, day: Int, takeId: String? = null): String {
        val first = "${code}_${authorId}_day$day"
        return if (takeId == null) first else "${first}_$takeId"
    }

    fun member(code: String, authorId: String) = "${code}_$authorId"

    fun reaction(code: String, targetAuthorId: String, authorId: String, day: Int, emoji: String): String {
        val scalars = emoji.codePoints().toArray().joinToString("-") { it.toString() }
        return "${code}_${targetAuthorId}_day${day}_${authorId}_$scalars"
    }

    fun poke(code: String, authorId: String, targetAuthorId: String, dayStamp: String) =
        "${code}_poke_${authorId}_${targetAuthorId}_$dayStamp"

    fun dayStamp(date: LocalDate): String = "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)

    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val INVITE_LENGTH = 6

    fun inviteCode(random: Random = Random.Default): String =
        (1..INVITE_LENGTH).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    fun normalizeInvite(raw: String): String? {
        val cleaned = raw.uppercase().filter { it in ALPHABET }
        return cleaned.takeIf { it.length == INVITE_LENGTH }
    }

    // Mirrors iOS Challenge.currentDay (sevenDay branch): local-calendar days since start, 1-based.
    fun dayIndex(startMillis: Long, now: Instant, zone: ZoneId): Int {
        val start = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate()
        val today = now.atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(start, today).toInt() + 1
    }

    fun dateForDay(startMillis: Long, day: Int, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate().plusDays((day - 1).toLong())

    const val ROOM_CAPACITY = 6
}

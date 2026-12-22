package com.cassie.oneday.data.rooms

import com.cassie.oneday.api.RoomApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

// Port of iOS RoomAPIClient+Members.fetchMembers: avatars download in parallel so one slow
// avatar doesn't hold up the whole room, and are skipped if the cached file already matches
// the member's current avatarKey.
object RoomMemberSync {
    @Serializable
    private data class CachedMember(
        val userId: String,
        val displayName: String,
        val avatarFileName: String? = null,
        val moodKind: String? = null,
        val moodDayMillis: Long? = null,
        val roomTitle: String? = null,
        val roomTitleAtMillis: Long? = null,
    )

    @Serializable
    private data class CachedList(val members: List<CachedMember> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    fun avatarFileName(userId: String): String =
        "avatar_" + userId.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")

    suspend fun fetchMembers(rooms: RoomApi, code: String, dir: File): List<MemberInfo> = coroutineScope {
        val members = rooms.members(code)
        dir.mkdirs()
        val avatars = members.map { m ->
            async {
                val key = m.avatarKey ?: return@async m.userID to null
                val dest = File(dir, "${avatarFileName(m.userID)}.png")
                val marker = File(dir, "${avatarFileName(m.userID)}.key")
                if (dest.exists() && marker.exists() && runCatching { marker.readText() }.getOrNull() == key) {
                    return@async m.userID to dest
                }
                val ok = runCatching { rooms.api.download(key, dest) }.isSuccess
                if (ok) {
                    marker.writeText(key)
                    m.userID to dest
                } else {
                    m.userID to null
                }
            }
        }.awaitAll().toMap()

        val result = members.map { m ->
            MemberInfo(
                userId = m.userID,
                displayName = m.displayName,
                avatarFile = avatars[m.userID],
                moodKind = m.moodKind,
                moodDayMillis = m.moodDay,
                roomTitle = m.roomTitle,
                roomTitleAtMillis = m.roomTitleAt,
            )
        }
        saveCache(result, dir)
        result
    }

    fun loadCached(dir: File): List<MemberInfo> {
        val file = File(dir, "members.json")
        if (!file.exists()) return emptyList()
        val cached = runCatching { json.decodeFromString(CachedList.serializer(), file.readText()) }.getOrNull()
            ?: return emptyList()
        return cached.members.map { c ->
            MemberInfo(
                userId = c.userId,
                displayName = c.displayName,
                avatarFile = c.avatarFileName?.let { File(dir, it) }?.takeIf { it.exists() },
                moodKind = c.moodKind,
                moodDayMillis = c.moodDayMillis,
                roomTitle = c.roomTitle,
                roomTitleAtMillis = c.roomTitleAtMillis,
            )
        }
    }

    @Synchronized
    private fun saveCache(members: List<MemberInfo>, dir: File) {
        val cached = members.map {
            CachedMember(
                it.userId, it.displayName, it.avatarFile?.name, it.moodKind, it.moodDayMillis,
                it.roomTitle, it.roomTitleAtMillis,
            )
        }
        dir.mkdirs()
        val tmp = File(dir, "members.json.tmp")
        tmp.writeText(json.encodeToString(CachedList.serializer(), CachedList(cached)))
        tmp.renameTo(File(dir, "members.json"))
    }
}

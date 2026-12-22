package com.cassie.oneday.ui.room

import com.cassie.oneday.data.rooms.MemberInfo
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.ClipBody
import java.io.File

// Port of iOS RoomFeed.Column: one grid cell per person for the selected day, "you" always
// first, then room members (alphabetical), then anyone else who has a clip but isn't a member.
data class RoomColumn(
    val id: String,
    val name: String,
    val isMine: Boolean,
    val avatarFile: File?,
    val clips: List<ClipBody>,
)

fun buildColumns(dayClips: List<ClipBody>, members: List<MemberInfo>, myId: String): List<RoomColumn> {
    fun key(c: ClipBody) = if (c.authorID == myId) myId else c.authorID
    val byAuthor = dayClips.groupBy(::key).mapValues { (_, clips) -> clips.sortedByDescending { it.recordedAt } }
    val avatarByMember = members.associate { it.userId to it.avatarFile }

    val seen = mutableSetOf(myId)
    val out = mutableListOf(
        RoomColumn(myId, Strings.pick("你", "You"), true, avatarByMember[myId], byAuthor[myId].orEmpty()),
    )

    members.filter { it.userId != myId }.sortedBy { it.displayName.ifBlank { it.userId } }.forEach { m ->
        if (seen.add(m.userId)) out += RoomColumn(m.userId, m.displayName, false, m.avatarFile, byAuthor[m.userId].orEmpty())
    }
    byAuthor.filterKeys { seen.add(it) }
        .toList()
        .sortedByDescending { (_, clips) -> clips.firstOrNull()?.recordedAt ?: 0L }
        .forEach { (authorId, clips) -> out += RoomColumn(authorId, clips.firstOrNull()?.authorName.orEmpty(), false, null, clips) }

    return out
}

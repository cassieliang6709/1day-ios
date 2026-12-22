package com.cassie.oneday.data.rooms

import java.io.File

// Mirrors iOS RoomAPIClient.RemoteMember, plus the locally cached avatar file.
data class MemberInfo(
    val userId: String,
    val displayName: String,
    val avatarFile: File? = null,
    val moodKind: String? = null,
    val moodDayMillis: Long? = null,
    val roomTitle: String? = null,
    val roomTitleAtMillis: Long? = null,
)

// iOS RoomSyncService.latestRoomTitle: a rename rides on the renamer's member record, and the
// newest one across members wins, so a rename on any phone reaches everyone.
fun latestRoomTitle(members: List<MemberInfo>): String? =
    members.filter { !it.roomTitle.isNullOrBlank() && it.roomTitleAtMillis != null }
        .maxByOrNull { it.roomTitleAtMillis ?: 0L }?.roomTitle

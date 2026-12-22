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

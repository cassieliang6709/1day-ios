package com.cassie.oneday.data.avatar

import android.content.Context
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Port of iOS AvatarStore: one PNG on disk plus a version stamp. Rooms remember which version they
// last received, so a new avatar uploads once per change instead of on every refresh.
class AvatarStore(context: Context) {
    val file = File(context.filesDir, "avatar/me.png")
    private val prefs = context.getSharedPreferences("avatar", Context.MODE_PRIVATE)

    private val _version = MutableStateFlow(if (file.exists()) file.lastModified() else null)
    val version: StateFlow<Long?> = _version.asStateFlow()

    fun save(png: ByteArray) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "me.png.tmp")
        tmp.writeBytes(png)
        tmp.renameTo(file)
        _version.value = file.lastModified()
    }

    fun publishedVersion(roomKey: String): Long? =
        prefs.getLong("room_$roomKey", -1L).takeIf { it >= 0 }

    fun markPublished(roomKey: String, version: Long) {
        prefs.edit().putLong("room_$roomKey", version).apply()
    }
}

object AvatarPublish {
    fun roomsNeedingUpload(codes: List<String>, current: Long?, published: (String) -> Long?): List<String> {
        if (current == null) return emptyList()
        return codes.filter { published(it) != current }
    }
}

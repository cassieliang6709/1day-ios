package com.cassie.oneday.data.rooms

import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.model.InteractionsBody
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

import java.io.File

// Port of iOS RoomContentCache: persists the last known-good clip list and interactions to
// disk, scoped to the signed-in account, so the room page still has something to show offline.
object RoomContentCache {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class ClipsSnapshot(val accountId: String? = null, val clips: List<ClipBody> = emptyList())

    @Serializable
    private data class InteractionsSnapshot(val accountId: String? = null, val value: InteractionsBody = InteractionsBody())

    fun saveClips(clips: List<ClipBody>, dir: File, accountId: String?) {
        write(File(dir, "clips.json"), json.encodeToString(ClipsSnapshot.serializer(), ClipsSnapshot(accountId, clips)))
    }

    fun loadClips(dir: File, accountId: String?): List<ClipBody>? {
        val file = File(dir, "clips.json")
        if (!file.exists()) return null
        val snapshot = runCatching { json.decodeFromString(ClipsSnapshot.serializer(), file.readText()) }.getOrNull()
            ?: return null
        return snapshot.clips.takeIf { snapshot.accountId == accountId }
    }

    fun saveInteractions(value: InteractionsBody, dir: File, accountId: String?) {
        write(
            File(dir, "interactions.json"),
            json.encodeToString(InteractionsSnapshot.serializer(), InteractionsSnapshot(accountId, value)),
        )
    }

    fun loadInteractions(dir: File, accountId: String?): InteractionsBody? {
        val file = File(dir, "interactions.json")
        if (!file.exists()) return null
        val snapshot = runCatching { json.decodeFromString(InteractionsSnapshot.serializer(), file.readText()) }.getOrNull()
            ?: return null
        return snapshot.value.takeIf { snapshot.accountId == accountId }
    }

    @Synchronized
    private fun write(dest: File, text: String) {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        tmp.writeText(text)
        tmp.renameTo(dest)
    }
}

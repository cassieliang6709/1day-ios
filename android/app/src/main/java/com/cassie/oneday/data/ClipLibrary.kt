package com.cassie.oneday.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

// The personal library ("我的"): every clip the user films lands here first (iOS ClipDraftStore).
@Serializable
data class LocalClip(
    val id: String,
    val fileName: String,
    val recordedAt: Long,
    val captionsJson: String? = null,
    val overlayText: String? = null,
    val orientation: String = "portrait",
    val cameraStyle: String = "camcorder",
    val sentTo: List<String> = emptyList(),
)

class ClipLibrary(context: Context) {
    val dir: File = File(context.filesDir, "clips").apply { mkdirs() }
    private val manifest = File(dir, "library.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _clips = MutableStateFlow(load())
    val clips: StateFlow<List<LocalClip>> = _clips.asStateFlow()

    fun file(clip: LocalClip) = File(dir, clip.fileName)

    @Synchronized
    fun add(clip: LocalClip) = write(_clips.value.filterNot { it.id == clip.id } + clip)

    @Synchronized
    fun update(id: String, change: (LocalClip) -> LocalClip) = write(_clips.value.map { if (it.id == id) change(it) else it })

    @Synchronized
    fun remove(id: String) {
        _clips.value.firstOrNull { it.id == id }?.let { file(it).delete() }
        write(_clips.value.filterNot { it.id == id })
    }

    private fun load(): List<LocalClip> =
        runCatching { json.decodeFromString(ListSerializer(LocalClip.serializer()), manifest.readText()) }.getOrDefault(emptyList())

    private fun write(list: List<LocalClip>) {
        val tmp = File(dir, "library.json.tmp")
        tmp.writeText(json.encodeToString(ListSerializer(LocalClip.serializer()), list))
        tmp.renameTo(manifest)
        _clips.value = list.sortedBy { it.recordedAt }
    }
}

package com.cassie.oneday.data.rooms

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

// Port of iOS RoomClipCache: decides which clip videos are already cached and current
// (keyed by videoKey, since that changes whenever a clip is replaced by a new take),
// which need downloading, and which stale local files should be removed.
object RoomClipCache {
    @Serializable
    data class Manifest(val versions: Map<String, String> = emptyMap())

    data class RemoteEntry(val id: String, val version: String?)
    data class Plan(val download: List<String>, val reuse: List<String>, val remove: List<String>)

    private val json = Json { ignoreUnknownKeys = true }
    private const val MANIFEST_NAME = "manifest.json"

    fun fileFor(id: String, dir: File): File = File(dir, "$id.mp4")

    fun plan(remote: List<RemoteEntry>, manifest: Manifest, cachedIds: Set<String>): Plan {
        val download = mutableListOf<String>()
        val reuse = mutableListOf<String>()
        for (entry in remote) {
            if (entry.version != null && manifest.versions[entry.id] == entry.version && cachedIds.contains(entry.id)) {
                reuse += entry.id
            } else {
                download += entry.id
            }
        }
        val remoteIds = remote.map { it.id }.toSet()
        val remove = cachedIds.filterNot { remoteIds.contains(it) }.sorted()
        return Plan(download, reuse, remove)
    }

    fun nextManifest(plan: Plan, remote: List<RemoteEntry>, downloaded: Set<String>, previous: Manifest): Manifest {
        val remoteIds = remote.map { it.id }.toSet()
        val kept = previous.versions.filterKeys { remoteIds.contains(it) }.toMutableMap()
        val current = (plan.reuse + downloaded).toSet()
        for (entry in remote) if (current.contains(entry.id)) kept[entry.id] = entry.version.orEmpty()
        return Manifest(kept)
    }

    fun loadManifest(dir: File): Manifest {
        val file = File(dir, MANIFEST_NAME)
        if (!file.exists()) return Manifest()
        return runCatching { json.decodeFromString(Manifest.serializer(), file.readText()) }.getOrDefault(Manifest())
    }

    @Synchronized
    fun saveManifest(manifest: Manifest, dir: File) {
        dir.mkdirs()
        val tmp = File(dir, "$MANIFEST_NAME.tmp")
        tmp.writeText(json.encodeToString(Manifest.serializer(), manifest))
        tmp.renameTo(File(dir, MANIFEST_NAME))
    }

    fun cachedIds(dir: File): Set<String> =
        (dir.listFiles { f -> f.isFile && f.name.endsWith(".mp4") }
            ?.map { it.name.removeSuffix(".mp4") } ?: emptyList()).toSet()

    fun removeFiles(ids: List<String>, dir: File) {
        ids.forEach { File(dir, "$it.mp4").delete() }
    }

    // Room cards use the newest clip as cover, person pages the oldest; fetch those two first,
    // then the rest newest-first (mirrors iOS RoomAPIClient.coverFirst).
    fun coverFirst(ids: List<String>, recordedAtMillis: Map<String, Long>): List<String> {
        val ordered = ids.sortedByDescending { recordedAtMillis[it] ?: 0L }.toMutableList()
        if (ordered.size > 2) {
            val oldest = ordered.removeAt(ordered.size - 1)
            ordered.add(1, oldest)
        }
        return ordered
    }
}

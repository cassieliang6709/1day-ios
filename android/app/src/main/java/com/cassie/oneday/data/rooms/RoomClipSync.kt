package com.cassie.oneday.data.rooms

import com.cassie.oneday.api.RoomApi
import com.cassie.oneday.model.ClipBody
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.Collections

// Port of iOS RoomAPIClient+Clips.fetchClips: downloads only the clip videos that changed,
// cover-first, at most 4 at a time, reporting the growing list after every file that lands
// so covers can show up one by one instead of after the whole room has downloaded.
object RoomClipSync {
    private const val PARALLEL_DOWNLOADS = 4

    suspend fun fetchClips(
        rooms: RoomApi,
        code: String,
        dir: File,
        accountId: String?,
        onProgress: (List<ClipBody>) -> Unit = {},
    ): List<ClipBody> = coroutineScope {
        val clips = rooms.clips(code)
        dir.mkdirs()
        val remote = clips.map { RoomClipCache.RemoteEntry(it.id, it.videoKey) }
        val previous = RoomClipCache.loadManifest(dir)
        val plan = RoomClipCache.plan(remote, previous, RoomClipCache.cachedIds(dir))
        val byId = clips.associateBy { it.id }
        val cached = RoomContentCache.loadClips(dir, accountId)?.associateBy { it.id } ?: emptyMap()
        val downloaded = Collections.synchronizedSet(mutableSetOf<String>())

        fun listFor(done: Set<String>): List<ClipBody> {
            val available = plan.reuse.toSet() + done
            return clips.mapNotNull { c -> if (available.contains(c.id)) c else cached[c.id] }
        }

        val recordedAt = clips.associate { it.id to it.recordedAt }
        val order = RoomClipCache.coverFirst(plan.download, recordedAt)
        val semaphore = Semaphore(PARALLEL_DOWNLOADS)
        order.map { id ->
            async {
                val clip = byId[id] ?: return@async
                semaphore.withPermit {
                    val ok = runCatching { rooms.api.download(clip.videoKey, RoomClipCache.fileFor(id, dir)) }.isSuccess
                    if (ok) {
                        downloaded.add(id)
                        // Save after every file so a quit mid-sync doesn't re-download what already landed.
                        RoomClipCache.saveManifest(RoomClipCache.nextManifest(plan, remote, downloaded, previous), dir)
                        onProgress(listFor(downloaded))
                    }
                }
            }
        }.forEach { it.await() }

        RoomClipCache.removeFiles(plan.remove, dir)
        RoomClipCache.saveManifest(RoomClipCache.nextManifest(plan, remote, downloaded, previous), dir)
        val result = listFor(downloaded)
        RoomContentCache.saveClips(result, dir, accountId)
        result
    }
}

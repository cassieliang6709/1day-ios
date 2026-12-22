package com.cassie.oneday.ui.mine

import android.content.Context
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.model.Mood
import com.cassie.oneday.model.MoodRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File
import java.time.Instant
import java.time.ZoneId

@Serializable
data class MoodEntry(val day: String, val mood: Mood, val note: String = "", val updatedAt: Long)

fun dayKey(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toString()

// Local-first mood diary, synced to the shared /moods endpoint (iOS Services/MoodStore.swift + Cloud/MoodSync.swift).
class MoodStore(context: Context) {
    private val dir = File(context.filesDir, "moods").apply { mkdirs() }
    private val file = File(dir, "moods.json")
    private val prefs = context.getSharedPreferences("oneday.mine.mood", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val syncLock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Serializable private data class Snapshot(val entries: List<MoodEntry> = emptyList(), val pending: List<String> = emptyList())

    private var pending: MutableSet<String>
    private val _entries: MutableStateFlow<Map<String, MoodEntry>>
    val entries: StateFlow<Map<String, MoodEntry>> get() = _entries.asStateFlow()

    init {
        val snapshot = load()
        _entries = MutableStateFlow(snapshot.entries.associateBy { it.day })
        pending = snapshot.pending.toMutableSet()
        scope.launch { sync() }
    }

    fun today(): MoodEntry? = entries.value[dayKey(System.currentTimeMillis())]

    fun mood(dayMillis: Long): MoodEntry? = entries.value[dayKey(dayMillis)]

    fun setMood(mood: Mood, dayMillis: Long = System.currentTimeMillis()) {
        val key = dayKey(dayMillis)
        val note = entries.value[key]?.note.orEmpty()
        write(MoodEntry(key, mood, note, System.currentTimeMillis()))
    }

    fun setNote(note: String, dayMillis: Long = System.currentTimeMillis()) {
        val key = dayKey(dayMillis)
        val existing = entries.value[key] ?: return
        val trimmed = note.take(120)
        if (trimmed == existing.note) return
        write(existing.copy(note = trimmed, updatedAt = System.currentTimeMillis()))
    }

    private fun write(entry: MoodEntry) {
        _entries.value = _entries.value + (entry.day to entry)
        pending += entry.day
        save()
        scope.launch { sync() }
    }

    suspend fun sync() {
        val api = OneDayApp.instance.api
        if (!api.isSignedIn) return
        syncLock.withLock {
            val rooms = OneDayApp.instance.rooms
            val outgoing = pending.mapNotNull { entries.value[it] }
            if (outgoing.isNotEmpty()) {
                runCatching {
                    rooms.putMoods(outgoing.map { MoodRow(it.day, it.mood.raw, it.note, it.updatedAt) })
                }.onSuccess {
                    pending -= outgoing.map { it.day }.toSet()
                    save()
                }
            }
            runCatching { fetchChanges(rooms) }
        }
    }

    // RoomApi.MoodPage types entries as raw JsonElement; decode each row defensively like iOS's Lossy<Row>.
    private suspend fun fetchChanges(rooms: com.cassie.oneday.api.RoomApi) {
        var cursor = prefs.getLong(cursorKey(), 0)
        repeat(50) {
            val page = rooms.moods(cursor)
            val rows = page.entries.mapNotNull { element ->
                runCatching { json.decodeFromJsonElement(MoodRow.serializer(), element) }.getOrNull()
            }
            merge(rows)
            cursor = page.cursor
            prefs.edit().putLong(cursorKey(), cursor).apply()
            if (!page.more) return
        }
    }

    private fun merge(rows: List<MoodRow>) {
        var changed = false
        var current = _entries.value
        for (row in rows) {
            val mood = Mood.entries.firstOrNull { it.raw == row.mood } ?: continue
            val incoming = MoodEntry(row.day, mood, row.note, row.updatedAt)
            val local = current[row.day]
            if (local != null && local.updatedAt >= incoming.updatedAt) continue
            current = current + (row.day to incoming)
            pending -= row.day
            changed = true
        }
        if (changed) {
            _entries.value = current
            save()
        }
    }

    private fun cursorKey() = "cursor.${OneDayApp.instance.account.authorId ?: ""}"

    private fun load(): Snapshot =
        runCatching { json.decodeFromString(Snapshot.serializer(), file.readText()) }.getOrDefault(Snapshot())

    private fun save() {
        val snapshot = Snapshot(entries.value.values.sortedBy { it.day }, pending.sorted())
        runCatching {
            val tmp = File(dir, "moods.json.tmp")
            tmp.writeText(json.encodeToString(Snapshot.serializer(), snapshot))
            tmp.renameTo(file)
        }
    }
}

object MoodHolder {
    val store: MoodStore by lazy { MoodStore(OneDayApp.instance) }
}

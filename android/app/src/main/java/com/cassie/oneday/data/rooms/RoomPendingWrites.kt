package com.cassie.oneday.data.rooms

import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable
data class PendingTitle(val title: String, val at: Long)

// iOS keeps a rename that hasn't reached the server (RoomSyncService.pendingRoomTitles) and never
// shows a left room again because its room list is local. Android's list comes from GET me/rooms,
// which still returns a room I own after I leave it, so leaving is remembered here until I rejoin,
// and the server-side delete is retried until it goes through. Keys carry the account id so a
// second account on the phone doesn't inherit the first one's leftovers.
class RoomPendingWrites(private val prefs: SharedPreferences) {
    private val json = Json { ignoreUnknownKeys = true }
    private val titleMap = MapSerializer(String.serializer(), PendingTitle.serializer())

    private fun key(account: String, code: String) = "$account/$code"

    fun title(account: String, code: String): PendingTitle? = synchronized(LOCK) { titles()[key(account, code)] }

    fun setTitle(account: String, code: String, value: PendingTitle?) = synchronized(LOCK) {
        val next = titles().toMutableMap()
        if (value == null) next.remove(key(account, code)) else next[key(account, code)] = value
        prefs.edit().putString(TITLES, json.encodeToString(titleMap, next)).apply()
    }

    fun clearTitleIf(account: String, code: String, value: PendingTitle) = synchronized(LOCK) {
        if (title(account, code) == value) setTitle(account, code, null)
    }

    fun left(account: String): Set<String> = codes(LEFT, account)

    fun undeleted(account: String): Set<String> = codes(UNDELETED, account)

    fun markLeft(account: String, code: String) = synchronized(LOCK) {
        edit(LEFT) { it + key(account, code) }
        edit(UNDELETED) { it + key(account, code) }
    }

    fun markDeleted(account: String, code: String) = synchronized(LOCK) { edit(UNDELETED) { it - key(account, code) } }

    fun rejoined(account: String, code: String) = synchronized(LOCK) {
        edit(LEFT) { it - key(account, code) }
        edit(UNDELETED) { it - key(account, code) }
    }

    private fun titles(): Map<String, PendingTitle> {
        val raw = prefs.getString(TITLES, null) ?: return emptyMap()
        return runCatching { json.decodeFromString(titleMap, raw) }.getOrDefault(emptyMap())
    }

    private fun codes(set: String, account: String): Set<String> {
        val prefix = "$account/"
        return prefs.getStringSet(set, emptySet()).orEmpty().filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }.toSet()
    }

    private fun edit(set: String, change: (Set<String>) -> Set<String>) {
        val current = prefs.getStringSet(set, emptySet()).orEmpty().toSet()
        prefs.edit().putStringSet(set, change(current)).apply()
    }

    private companion object {
        // RoomRepository makes a fresh instance per call, so the lock lives here, not on the instance.
        val LOCK = Any()
        const val TITLES = "titles.v1"
        const val LEFT = "left.v1"
        const val UNDELETED = "undeleted.v1"
    }
}

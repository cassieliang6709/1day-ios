package com.cassie.oneday.ui.rooms

import android.content.Context
import com.cassie.oneday.OneDayApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// iOS PlansHomeView.roomSeenAt: when I last looked inside each room, so the home card can show a
// "new clips" dot only for friends' clips filmed after that.
object RoomSeen {
    private val prefs by lazy { OneDayApp.instance.getSharedPreferences("oneday.roomSeenAt", Context.MODE_PRIVATE) }
    private val _seen by lazy { MutableStateFlow(prefs.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()) }
    val seen: StateFlow<Map<String, Long>> get() = _seen.asStateFlow()

    fun markSeen(code: String, nowMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(code, nowMillis).apply()
        _seen.value = _seen.value + (code to nowMillis)
    }

    fun hasNew(seenAt: Long?, latestAt: Long?, latestIsMine: Boolean): Boolean {
        if (latestAt == null || latestIsMine) return false
        return seenAt == null || latestAt > seenAt
    }
}

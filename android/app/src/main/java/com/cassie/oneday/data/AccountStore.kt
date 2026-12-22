package com.cassie.oneday.data

import android.content.Context
import com.cassie.oneday.api.Session
import com.cassie.oneday.api.SessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AccountStore(context: Context, private val sessions: SessionStore) {
    private val prefs = context.getSharedPreferences("oneday.account", Context.MODE_PRIVATE)
    private val _session = MutableStateFlow(sessions.load())
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val _displayName = MutableStateFlow(prefs.getString(NAME, "").orEmpty())
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    init {
        sessions.observe { _session.value = it }
    }

    val authorId: String? get() = _session.value?.authorId

    fun setDisplayName(name: String) {
        prefs.edit().putString(NAME, name).apply()
        _displayName.value = name
    }

    private companion object {
        const val NAME = "displayName"
    }
}

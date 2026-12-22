package com.cassie.oneday.ui.shell

import androidx.navigation.NavController

object Routes {
    const val TABS = "tabs"
    const val TAB_REQUEST = "tab"
    const val ROOM = "room/{code}"
    fun room(code: String) = "room/$code"
    const val CHAT = "chat/{code}"
    fun chat(code: String) = "chat/$code"
    const val PERSON = "person/{code}/{author}"
    fun person(code: String, author: String) = "person/$code/${android.net.Uri.encode(author)}"
    const val SETTINGS = "settings"
    const val SIGN_IN = "signin"
    const val EMAIL_SIGN_IN = "signin/email"
    const val MINE = "mine"
    const val FILM = "film"
    const val JOIN = "join?code={code}"
    fun join(code: String?) = if (code == null) "join" else "join?code=$code"
    const val CREATE = "create"
}

enum class Tab { CAMERA, ROOMS }

// Pages pushed on top of the tabs (room, mine) need to land on a specific tab, not just whichever
// one was showing before; the request rides on the tabs entry's saved state so it survives the pop.
fun NavController.openTab(tab: Tab) {
    getBackStackEntry(Routes.TABS).savedStateHandle[Routes.TAB_REQUEST] = tab.name
    popBackStack(Routes.TABS, inclusive = false)
}

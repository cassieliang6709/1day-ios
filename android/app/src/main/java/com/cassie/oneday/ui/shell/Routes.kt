package com.cassie.oneday.ui.shell

object Routes {
    const val TABS = "tabs"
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

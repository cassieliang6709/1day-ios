package com.cassie.oneday.ui.settings

import com.cassie.oneday.OneDayApp
import com.cassie.oneday.i18n.Strings
import kotlinx.serialization.Serializable

@Serializable private data class MineNamesBody(val names: List<String> = emptyList())
@Serializable private data class DeleteNamesBody(val names: List<String>)
@Serializable private data class OwnerNamePatch(val ownerName: String)

// Mirrors AccountDeletionCoordinator.swift / AccountDeletionService.swift, but reads the record
// inventory straight from GET rooms/{code}/mine instead of a local Challenge cache: Android has no
// equivalent cache, and the live "mine" list already shrinks as records are deleted, so re-running
// this after a dropped connection only deletes what is still left (same resumability, no journal file).
suspend fun deleteAccount() {
    val app = OneDayApp.instance
    val api = app.api
    val rooms = app.rooms

    val mine = rooms.myRooms()

    val names = mutableSetOf<String>()
    for (code in mine.memberCodes) {
        names += api.get(MineNamesBody.serializer(), "rooms", code, "mine").names
    }
    names.toList().chunked(500).forEach { chunk ->
        api.send("POST", listOf("records", "delete"), DeleteNamesBody.serializer(), DeleteNamesBody(chunk))
    }

    api.sendEmpty("DELETE", "me", "private")

    val deletedName = Strings.pick("已注销的用户", "A former member")
    for (room in mine.owned) {
        api.send("PATCH", listOf("rooms", room.code), OwnerNamePatch.serializer(), OwnerNamePatch(deletedName))
    }

    api.signOut()
}

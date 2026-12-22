package com.cassie.oneday.ui.social

import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.Ids
import com.cassie.oneday.model.CommentBody
import com.cassie.oneday.model.CommentWrite
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

// Mirrors iOS RoomChatMessage / RoomChatEntry (Models/RoomChatState.swift).
data class ChatMessage(
    val id: String,
    val authorId: String,
    val authorName: String,
    val text: String,
    val createdAt: Long,
    val moment: Int?,
)

enum class ChatDelivery { SENDING, SENT, FAILED }

data class ChatEntry(val message: ChatMessage, val delivery: ChatDelivery) {
    val id: String get() = message.id
}

enum class ChatError { FETCH, SEND, DELETE, TOO_LONG }

private const val MAX_MESSAGE_LENGTH = 2_000

@Serializable private data class MissingRequest(val ids: List<String>)
@Serializable private data class MissingResponse(val missing: List<String> = emptyList(), val elsewhere: List<String> = emptyList())

// Simplified Android counterpart of RoomChatSession: no on-disk archive (the iOS "pending outbox"
// persistence), kept in-memory for the lifetime of the chat screen and re-fetched from the server
// whenever the screen is reopened.
class ChatSession(private val code: String, private val myId: String) {
    private val _entries = MutableStateFlow<List<ChatEntry>>(emptyList())
    val entries: StateFlow<List<ChatEntry>> = _entries.asStateFlow()

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private val _deletingIds = MutableStateFlow<Set<String>>(emptySet())
    val deletingIds: StateFlow<Set<String>> = _deletingIds.asStateFlow()

    private val _error = MutableStateFlow<ChatError?>(null)
    val error: StateFlow<ChatError?> = _error.asStateFlow()

    private val deletedIds = mutableSetOf<String>()
    private var refreshing = false

    fun setDraft(text: String) {
        _draft.value = text
    }

    val canSend: Boolean
        get() {
            val trimmed = _draft.value.trim()
            return trimmed.isNotEmpty() && trimmed.length <= MAX_MESSAGE_LENGTH
        }

    suspend fun send(authorName: String, moment: Int?) {
        val text = _draft.value.trim()
        if (text.isEmpty()) return
        if (text.length > MAX_MESSAGE_LENGTH) {
            _error.value = ChatError.TOO_LONG
            return
        }
        val message = ChatMessage(Ids.upperUuid(), myId, authorName, text, System.currentTimeMillis(), moment)
        _entries.update { it + ChatEntry(message, ChatDelivery.SENDING) }
        _draft.value = ""
        transmit(message)
    }

    suspend fun retry(id: String) {
        val entry = _entries.value.firstOrNull { it.id == id && it.delivery == ChatDelivery.FAILED } ?: return
        _entries.update { list -> list.map { if (it.id == id) it.copy(delivery = ChatDelivery.SENDING) else it } }
        transmit(entry.message)
    }

    private suspend fun transmit(message: ChatMessage) {
        try {
            OneDayApp.instance.rooms.putComment(
                message.id,
                CommentWrite(code, message.moment, message.text, message.authorName, null, message.createdAt),
            )
            acknowledge(message)
            _error.value = null
        } catch (e: Exception) {
            _entries.update { list -> list.map { if (it.id == message.id) it.copy(delivery = ChatDelivery.FAILED) else it } }
            _error.value = ChatError.SEND
        }
    }

    private fun acknowledge(message: ChatMessage) {
        if (deletedIds.contains(message.id)) return
        _entries.update { list ->
            val index = list.indexOfFirst { it.id == message.id }
            if (index >= 0) list.toMutableList().also { it[index] = ChatEntry(message, ChatDelivery.SENT) }
            else list + ChatEntry(message, ChatDelivery.SENT)
        }
    }

    suspend fun delete(id: String) {
        val entry = _entries.value.firstOrNull { it.id == id } ?: return
        if (entry.message.authorId != myId || entry.delivery != ChatDelivery.SENT || _deletingIds.value.contains(id)) return
        _deletingIds.update { it + id }
        try {
            OneDayApp.instance.rooms.deleteComment(id)
        } catch (e: Exception) {
            _error.value = ChatError.DELETE
            _deletingIds.update { it - id }
            return
        }
        _deletingIds.update { it - id }
        deletedIds += id
        _entries.update { list -> list.filterNot { it.id == id } }
    }

    suspend fun refresh() {
        if (refreshing) return
        refreshing = true
        try {
            val candidates = _entries.value.filter { it.delivery == ChatDelivery.SENT }.map { it.id }.toSet()
            val messages = try {
                OneDayApp.instance.rooms.comments(code).mapNotNull(::decode)
            } catch (e: Exception) {
                _error.value = ChatError.FETCH
                return
            }
            val present = messages.map { it.id }.toSet()
            val absent = candidates - present
            val missing = if (absent.isEmpty()) emptySet() else confirmMissing(absent)
            messages.forEach(::acknowledge)
            if (missing.isNotEmpty()) {
                deletedIds += missing
                _entries.update { list -> list.filterNot { missing.contains(it.id) } }
            }
            _error.value = null
        } finally {
            refreshing = false
        }
    }

    private suspend fun confirmMissing(ids: Set<String>): Set<String> {
        val api = OneDayApp.instance.api
        return try {
            val text = api.send(
                "POST", listOf("rooms", code, "comments", "missing"),
                MissingRequest.serializer(), MissingRequest(ids.toList()),
            )
            val decoded = api.decode(MissingResponse.serializer(), text)
            // "elsewhere" 说明有 id 跑到别的房间了，状态不对劲：保守起见不当成"已删除"处理。
            if (decoded.elsewhere.isNotEmpty()) emptySet() else decoded.missing.toSet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    private fun decode(body: CommentBody): ChatMessage? {
        if (body.roomCode != code || body.authorID.isEmpty()) return null
        return ChatMessage(body.id, body.authorID, body.authorName, body.text, body.createdAt, body.day?.takeIf { it > 0 })
    }
}

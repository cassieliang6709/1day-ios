package com.cassie.oneday.api

import com.cassie.oneday.model.CaptionPatch
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.model.ClipWrite
import com.cassie.oneday.model.ClipsBody
import com.cassie.oneday.model.CommentBody
import com.cassie.oneday.model.CommentWrite
import com.cassie.oneday.model.CommentsBody
import com.cassie.oneday.model.InteractionsBody
import com.cassie.oneday.model.MemberBody
import com.cassie.oneday.model.MemberWrite
import com.cassie.oneday.model.MembersBody
import com.cassie.oneday.model.MoodRow
import com.cassie.oneday.model.MyRoomsBody
import com.cassie.oneday.model.PokeWrite
import com.cassie.oneday.model.ReactionWrite
import com.cassie.oneday.model.RoomBody
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import java.io.File

class RoomApi(val api: OneDayApi) {
    suspend fun myRooms(): MyRoomsBody = api.get(MyRoomsBody.serializer(), "me", "rooms")

    suspend fun fetchRoom(code: String): RoomBody = api.get(RoomBody.serializer(), "rooms", code)

    suspend fun createRoom(title: String, ownerName: String): RoomBody {
        repeat(5) {
            val body = RoomBody(code = Ids.inviteCode(), title = title, ownerName = ownerName)
            try {
                val text = api.send("POST", listOf("rooms"), RoomBody.serializer(), body)
                return api.decode(RoomBody.serializer(), text)
            } catch (e: ApiFailure.Conflict) {
                return@repeat
            }
        }
        throw ApiFailure.Conflict
    }

    suspend fun members(code: String): List<MemberBody> = api.get(MembersBody.serializer(), "rooms", code, "members").members

    suspend fun writeMember(code: String, write: MemberWrite) {
        api.send("PUT", listOf("rooms", code, "members", "me"), MemberWrite.serializer(), write)
    }

    suspend fun clips(code: String): List<ClipBody> = api.get(ClipsBody.serializer(), "rooms", code, "clips").clips

    suspend fun uploadClip(
        code: String, day: Int, authorId: String, authorName: String, file: File,
        recordedAt: Long, overlayText: String?, captionsJson: String?, takeId: String? = null,
    ) {
        val type = if (file.extension.lowercase() == "mp4") "video/mp4" else "video/quicktime"
        val key = api.upload(file, type)
        api.send(
            "PUT", listOf("clips", Ids.clip(code, authorId, day, takeId)), ClipWrite.serializer(),
            ClipWrite(code, day, authorName, recordedAt, key, overlayText, captionsJson),
        )
    }

    suspend fun patchCaption(clipId: String, overlayText: String?, captionsJson: String?) {
        try {
            api.send("PATCH", listOf("clips", clipId), CaptionPatch.serializer(), CaptionPatch(overlayText, captionsJson))
        } catch (e: ApiFailure.NotFound) {
            return
        }
    }

    suspend fun setReaction(
        code: String, day: Int, authorId: String, authorName: String, targetAuthorId: String, emoji: String, on: Boolean,
    ) {
        val id = Ids.reaction(code, targetAuthorId, authorId, day, emoji)
        if (on) api.send("PUT", listOf("reactions", id), ReactionWrite.serializer(), ReactionWrite(code, day, emoji, authorName, targetAuthorId))
        else api.sendEmpty("DELETE", "reactions", id)
    }

    suspend fun interactions(code: String): InteractionsBody = api.get(InteractionsBody.serializer(), "rooms", code, "interactions")

    suspend fun comments(code: String): List<CommentBody> = api.get(CommentsBody.serializer(), "rooms", code, "comments").comments

    suspend fun putComment(id: String, write: CommentWrite) {
        api.send("PUT", listOf("comments", id), CommentWrite.serializer(), write)
    }

    suspend fun deleteComment(id: String) {
        api.sendEmpty("DELETE", "comments", id)
    }

    // iOS RoomAPIClient.myRecordNames: my member record is added locally too, so leaving still
    // drops it even if the server's list comes back without it.
    suspend fun myRecordNames(code: String, authorId: String): Set<String> =
        api.get(RecordNames.serializer(), "rooms", code, "mine").names.toSet() + "${code}_$authorId"

    suspend fun deleteRecords(names: Set<String>): Set<String> = names.sorted().chunked(500).flatMap { chunk ->
        val text = api.send("POST", listOf("records", "delete"), RecordNames.serializer(), RecordNames(chunk))
        api.decode(Confirmed.serializer(), text).confirmed
    }.toSet()

    @Serializable private data class RecordNames(val names: List<String> = emptyList())
    @Serializable private data class Confirmed(val confirmed: List<String> = emptyList())

    suspend fun poke(code: String, authorId: String, authorName: String, targetAuthorId: String, dayStamp: String) {
        api.send(
            "PUT", listOf("pokes", Ids.poke(code, authorId, targetAuthorId, dayStamp)), PokeWrite.serializer(),
            PokeWrite(code, authorName, targetAuthorId),
        )
    }

    object MoodRows : LossyListSerializer<MoodRow>(MoodRow.serializer())

    @Serializable
    data class MoodPage(
        @Serializable(with = MoodRows::class) val entries: List<MoodRow> = emptyList(),
        val cursor: Long = 0,
        val more: Boolean = false,
    )
    @Serializable private data class MoodPut(val entries: List<MoodRow>)

    suspend fun moods(after: Long): MoodPage = api.get(MoodPage.serializer(), "moods", query = mapOf("after" to after.toString()))

    suspend fun putMoods(rows: List<MoodRow>) {
        rows.chunked(200).forEach { api.send("PUT", listOf("moods"), MoodPut.serializer(), MoodPut(it)) }
    }
}

package com.cassie.oneday.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class RoomBody(
    val code: String,
    val title: String,
    val startDate: Long? = null,
    val ownerID: String? = null,
    val ownerName: String,
    val mode: String = "sevenDay",
    val clipLength: String = "tiny",
    val orientation: String = "portrait",
    val cameraStyle: String? = null,
    val templateName: String? = null,
    val momentTitles: String? = null,
)

@Serializable
data class MyRoomsBody(
    val memberCodes: List<String> = emptyList(),
    val owned: List<RoomBody> = emptyList(),
    val displayName: String? = null,
    val avatarKey: String? = null,
)

@Serializable
data class MemberBody(
    val userID: String,
    val displayName: String = "",
    val avatarKey: String? = null,
    val moodKind: String? = null,
    val moodDay: Long? = null,
    val roomTitle: String? = null,
    val roomTitleAt: Long? = null,
)

@Serializable
data class MembersBody(val members: List<MemberBody> = emptyList())

@Serializable
data class MemberWrite(
    val displayName: String? = null,
    val joinedAt: Long? = null,
    val avatarKey: String? = null,
    val moodKind: String? = null,
    val moodDay: Long? = null,
    val roomTitle: String? = null,
    val roomTitleAt: Long? = null,
)

@Serializable
data class ClipBody(
    val id: String,
    val day: Int,
    val authorID: String,
    val authorName: String,
    val recordedAt: Long,
    val videoKey: String,
    val overlayText: String? = null,
    val captionSticker: String? = null,
    val captionsJSON: String? = null,
)

@Serializable
data class ClipsBody(val clips: List<ClipBody> = emptyList())

@Serializable
data class ClipWrite(
    val roomCode: String,
    val day: Int,
    val authorName: String,
    val recordedAt: Long,
    val videoKey: String,
    val overlayText: String?,
    val captionsJSON: String?,
)

@Serializable
data class CaptionPatch(val overlayText: String?, val captionsJSON: String?)

@Serializable
data class ReactionBody(
    val day: Int,
    val emoji: String,
    val authorID: String,
    val authorName: String,
    val targetAuthorID: String,
    val createdAt: Long,
)

@Serializable
data class ReactionWrite(
    val roomCode: String,
    val day: Int,
    val emoji: String,
    val authorName: String,
    val targetAuthorID: String,
)

@Serializable
data class CommentBody(
    val id: String,
    val roomCode: String,
    val day: Int? = null,
    val text: String,
    val authorID: String,
    val authorName: String,
    val targetAuthorID: String? = null,
    val createdAt: Long,
)

@Serializable
data class CommentWrite(
    val roomCode: String,
    val day: Int?,
    val text: String,
    val authorName: String,
    val targetAuthorID: String?,
    val createdAt: Long?,
)

@Serializable
data class InteractionsBody(
    val reactions: List<ReactionBody> = emptyList(),
    val comments: List<CommentBody> = emptyList(),
)

@Serializable
data class CommentsBody(val comments: List<CommentBody> = emptyList())

@Serializable
data class PokeWrite(val roomCode: String, val authorName: String, val targetAuthorID: String)

@Serializable
data class MoodRow(val day: String, val mood: String, val note: String = "", val updatedAt: Long)

enum class Mood(val raw: String) { HAPPY("happy"), CALM("calm"), TIRED("tired"), SAD("sad"), ANGRY("angry") }

@Serializable
data class CaptionSticker(
    val x: Double = 0.5,
    val y: Double = 0.43,
    val style: String = "outline",
    val scale: Double = 1.0,
    val angle: Double = 0.0,
    val tint: String? = null,
)

@Serializable
data class Caption(
    val id: String,
    val text: String,
    val sticker: CaptionSticker? = null,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

        // iOS Caption.cloudJSON: overlayText must equal the first caption's trimmed text or iOS drops the list.
        fun cloudJson(captions: List<Caption>): String? =
            if (captions.isEmpty()) null else json.encodeToString(kotlinx.serialization.builtins.ListSerializer(serializer()), captions)

        fun firstText(captions: List<Caption>): String? =
            captions.firstNotNullOfOrNull { c -> c.text.trim().takeIf { it.isNotEmpty() } }

        fun fromCloud(captionsJson: String?, overlayText: String?): List<Caption> {
            val old = overlayText?.trim()?.takeIf { it.isNotEmpty() }?.let {
                listOf(Caption(com.cassie.oneday.api.Ids.upperUuid(), it))
            } ?: emptyList()
            val list = captionsJson?.let {
                runCatching { json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(serializer()), it) }.getOrNull()
            } ?: return old
            return if (firstText(list) == firstText(old)) list else old
        }
    }
}

@Serializable
data class SessionBody(val token: String, val userId: String, val expiresAt: Long)

@Serializable
data class MediaKey(val key: String)

@Serializable
data class IdentityTokenBody(val identityToken: String)

@Serializable
data class EmailStartBody(val email: String, val language: String)

@Serializable
data class EmailVerifyBody(val email: String, val code: String)

@Serializable
data class EmailErrorBody(val error: String = "", val retryAfter: Int? = null, val attemptsLeft: Int? = null)

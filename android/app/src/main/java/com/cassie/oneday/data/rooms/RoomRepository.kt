package com.cassie.oneday.data.rooms

import android.content.Context
import android.util.Log
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.Ids
import com.cassie.oneday.api.RoomApi
import com.cassie.oneday.data.avatar.AvatarPublish
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.model.CommentBody
import com.cassie.oneday.model.CommentWrite
import com.cassie.oneday.model.InteractionsBody
import com.cassie.oneday.model.MemberWrite
import com.cassie.oneday.model.ReactionBody
import com.cassie.oneday.model.RoomBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

// Android port of iOS RoomSyncService: the single place that talks to RoomApi for rooms, backed
// by RoomClipCache/RoomContentCache/RoomMemberSync/RoomClipSync for on-disk caching so the room
// page still shows the last known state offline. Other screens (rooms list, room page, chat,
// person page, camera upload) read it only through the StateFlows and suspend functions below:
// rooms, room(code), members(code), clips(code), interactions(code), refresh(), refreshRoom(code).
object RoomRepository {
    private const val TAG = "RoomRepository"
    private val app get() = OneDayApp.instance
    private val roomsApi: RoomApi get() = app.rooms
    private val accountId: String? get() = app.account.authorId
    private val root: File by lazy { File(app.filesDir, "rooms").apply { mkdirs() } }
    private val pending get() = RoomPendingWrites(app.getSharedPreferences("oneday.rooms.pending", Context.MODE_PRIVATE))

    // Leaving is started from a page that closes right away; the server delete must outlive it.
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _rooms = MutableStateFlow<List<RoomBody>>(emptyList())
    val rooms: StateFlow<List<RoomBody>> = _rooms.asStateFlow()

    private val _myDisplayName = MutableStateFlow<String?>(null)
    val myDisplayName: StateFlow<String?> = _myDisplayName.asStateFlow()

    private val roomFlows = ConcurrentHashMap<String, MutableStateFlow<RoomBody?>>()
    private val memberFlows = ConcurrentHashMap<String, MutableStateFlow<List<MemberInfo>>>()
    private val clipFlows = ConcurrentHashMap<String, MutableStateFlow<List<ClipBody>>>()
    private val interactionFlows = ConcurrentHashMap<String, MutableStateFlow<InteractionsBody>>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    // Everything above is per account. Without this, signing out or switching accounts keeps
    // showing the previous account's rooms until the process dies.
    fun forgetAccount() {
        _rooms.value = emptyList()
        _myDisplayName.value = null
        roomFlows.values.forEach { it.value = null }
        memberFlows.values.forEach { it.value = emptyList() }
        clipFlows.values.forEach { it.value = emptyList() }
        interactionFlows.values.forEach { it.value = InteractionsBody() }
        roomFlows.clear()
        memberFlows.clear()
        clipFlows.clear()
        interactionFlows.clear()
    }

    private fun dirFor(code: String) = File(root, code).apply { mkdirs() }
    private fun lockFor(code: String) = locks.getOrPut(code) { Mutex() }

    private fun roomFlow(code: String) =
        roomFlows.getOrPut(code) { MutableStateFlow(_rooms.value.firstOrNull { it.code == code }) }

    private fun memberFlow(code: String) =
        memberFlows.getOrPut(code) { MutableStateFlow(RoomMemberSync.loadCached(File(dirFor(code), "members"))) }

    private fun clipFlow(code: String) =
        clipFlows.getOrPut(code) { MutableStateFlow(RoomContentCache.loadClips(dirFor(code), accountId).orEmpty()) }

    private fun interactionFlow(code: String) =
        interactionFlows.getOrPut(code) {
            MutableStateFlow(RoomContentCache.loadInteractions(dirFor(code), accountId) ?: InteractionsBody())
        }

    fun room(code: String): StateFlow<RoomBody?> = roomFlow(code)
    fun members(code: String): StateFlow<List<MemberInfo>> = memberFlow(code)
    fun clips(code: String): StateFlow<List<ClipBody>> = clipFlow(code)
    fun interactions(code: String): StateFlow<InteractionsBody> = interactionFlow(code)

    fun clipFile(code: String, clip: ClipBody): File = RoomClipCache.fileFor(clip.id, dirFor(code))

    /** Refreshes the signed-in user's room list: owned rooms plus one fetch per joined room code. */
    suspend fun refresh() {
        val body = runCatching { roomsApi.myRooms() }.getOrNull() ?: return
        val me = accountId
        val left = me?.let { pending.left(it) }.orEmpty()
        _myDisplayName.value = body.displayName
        val known = body.owned.filterNot { it.code in left }.associateBy { it.code }.toMutableMap()
        val toFetch = body.memberCodes.filterNot { known.containsKey(it) || it in left }
        val fetched = coroutineScope {
            toFetch.map { code -> async { runCatching { roomsApi.fetchRoom(code) }.getOrNull() } }.awaitAll()
        }.filterNotNull()
        fetched.forEach { known[it.code] = it }
        val list = known.values.sortedByDescending { it.startDate ?: 0L }
        val titled = list.map(::withMemberTitle)
        _rooms.value = titled
        titled.forEach { roomFlow(it.code).value = it }
        runCatching { publishAvatar() }
        if (me != null) {
            pending.undeleted(me).forEach { background.launch { deleteMine(me, it) } }
            titled.forEach { publishTitle(it.code, me) }
        }
    }

    /** Pulls one room's metadata, members (with avatars), clips (with cover-first video download) and interactions. */
    suspend fun refreshRoom(code: String) = lockFor(code).withLock {
        accountId?.let { publishTitle(code, it) }
        val dir = dirFor(code)
        coroutineScope {
            launch { runCatching { roomsApi.fetchRoom(code) }.onSuccess { roomFlow(code).value = it } }
            launch {
                runCatching { RoomMemberSync.fetchMembers(roomsApi, code, File(dir, "members")) }
                    .onSuccess { memberFlow(code).value = it }
            }
            launch {
                runCatching { roomsApi.interactions(code) }.onSuccess { fresh ->
                    val merged = InteractionsBody(fresh.reactions, fresh.comments)
                    interactionFlow(code).value = merged
                    RoomContentCache.saveInteractions(merged, dir, accountId)
                }
            }
            launch {
                runCatching {
                    RoomClipSync.fetchClips(roomsApi, code, dir, accountId) { partial -> clipFlow(code).value = partial }
                }.onSuccess { clipFlow(code).value = it }
            }
        }
        roomFlow(code).value?.let(::withMemberTitle)?.let(::replaceRoom)
    }

    private fun withMemberTitle(room: RoomBody): RoomBody {
        // iOS latestRoomTitle: a rename still waiting to upload beats whatever the members say.
        val waiting = accountId?.let { pending.title(it, room.code) }?.title
        val title = waiting ?: latestRoomTitle(memberFlow(room.code).value) ?: return room
        return if (title == room.title) room else room.copy(title = title)
    }

    private fun replaceRoom(room: RoomBody) {
        roomFlow(room.code).value = room
        _rooms.value = _rooms.value.map { if (it.code == room.code) room else it }
    }

    // iOS ChallengeStore.renameRoom: shows the new title at once, then publishes it on my member record.
    suspend fun renameRoom(code: String, title: String) {
        val name = title.trim()
        val room = roomFlow(code).value ?: return
        val me = accountId ?: return
        if (name.isEmpty() || name == room.title) return
        val at = System.currentTimeMillis()
        pending.setTitle(me, code, PendingTitle(name, at))
        val myName = app.account.displayName.value
        val others = memberFlow(code).value.filterNot { it.userId == me }
        val mine = memberFlow(code).value.firstOrNull { it.userId == me } ?: MemberInfo(me, myName)
        memberFlow(code).value = others + mine.copy(roomTitle = name, roomTitleAtMillis = at)
        replaceRoom(room.copy(title = name))
        publishTitle(code, me)
    }

    // iOS RoomSyncService.publishRoomTitle: the title stays pending until the server has it, and
    // every later refresh tries again.
    private suspend fun publishTitle(code: String, me: String) {
        val title = pending.title(me, code) ?: return
        val myName = app.account.displayName.value.ifBlank { null }
        runCatching { roomsApi.writeMember(code, MemberWrite(displayName = myName, roomTitle = title.title, roomTitleAt = title.at)) }
            .onSuccess { pending.clearTitleIf(me, code, title) }
            .onFailure { Log.w(TAG, "room title failed", it) }
    }

    suspend fun createRoom(title: String, ownerName: String): RoomBody {
        val room = roomsApi.createRoom(title, ownerName)
        accountId?.let { pending.rejoined(it, room.code) }
        _rooms.value = listOf(room) + _rooms.value.filterNot { it.code == room.code }
        roomFlow(room.code).value = room
        return room
    }

    suspend fun joinRoom(code: String, displayName: String): RoomBody {
        val room = roomsApi.fetchRoom(code)
        roomsApi.writeMember(code, MemberWrite(displayName = displayName.ifBlank { null }, joinedAt = System.currentTimeMillis()))
        accountId?.let { pending.rejoined(it, code) }
        _rooms.value = listOf(room) + _rooms.value.filterNot { it.code == code }
        roomFlow(code).value = room
        return room
    }

    // Keyed by account so a second account on this phone still sends its avatar. Uploads the avatar once and points every room that hasn't seen this version at the same key.
    suspend fun publishAvatar() {
        val me = accountId ?: return
        val store = app.avatar
        val version = store.version.value ?: return
        val codes = AvatarPublish.roomsNeedingUpload(_rooms.value.map { it.code }, version) { store.publishedVersion("$me/$it") }
        if (codes.isEmpty()) return
        val key = roomsApi.api.upload(store.file, "image/png")
        val name = app.account.displayName.value.ifBlank { null }
        codes.forEach { code ->
            runCatching { roomsApi.writeMember(code, MemberWrite(displayName = name, avatarKey = key)) }
                .onSuccess { store.markPublished("$me/$code", version) }
        }
    }

    // iOS ChallengeStore.delete + RoomSyncService.clearRoom/leaveRemotely: the room is gone here at
    // once, and my clips, reactions, comments, pokes and member record are deleted on the server.
    fun leaveRoom(code: String) {
        _rooms.value = _rooms.value.filterNot { it.code == code }
        roomFlows.remove(code)
        memberFlows.remove(code)
        clipFlows.remove(code)
        interactionFlows.remove(code)
        File(root, code).deleteRecursively()
        val me = accountId ?: return
        pending.setTitle(me, code, null)
        pending.markLeft(me, code)
        background.launch { deleteMine(me, code) }
    }

    private suspend fun deleteMine(me: String, code: String) {
        runCatching {
            val names = roomsApi.myRecordNames(code, me)
            roomsApi.deleteRecords(names).containsAll(names)
        }.onSuccess { done ->
            if (done) pending.markDeleted(me, code) else Log.w(TAG, "leave left records behind in $code")
        }.onFailure { Log.w(TAG, "leave failed", it) }
    }

    suspend fun setReaction(
        code: String, day: Int, authorId: String, authorName: String, targetAuthorId: String, emoji: String, on: Boolean,
    ) {
        val current = interactionFlow(code).value
        val without = current.reactions.filterNot {
            it.day == day && it.authorID == authorId && it.targetAuthorID == targetAuthorId && it.emoji == emoji
        }
        val next = if (on) {
            without + ReactionBody(day, emoji, authorId, authorName, targetAuthorId, System.currentTimeMillis())
        } else {
            without
        }
        interactionFlow(code).value = current.copy(reactions = next)
        RoomContentCache.saveInteractions(interactionFlow(code).value, dirFor(code), accountId)
        runCatching { roomsApi.setReaction(code, day, authorId, authorName, targetAuthorId, emoji, on) }
    }

    suspend fun poke(code: String, authorId: String, authorName: String, targetAuthorId: String) {
        runCatching { roomsApi.poke(code, authorId, authorName, targetAuthorId, Ids.dayStamp(LocalDate.now())) }
    }

    suspend fun postComment(code: String, day: Int, text: String, authorId: String, authorName: String, targetAuthorId: String) {
        val id = Ids.upperUuid()
        val now = System.currentTimeMillis()
        val current = interactionFlow(code).value
        val comment = CommentBody(
            id = id, roomCode = code, day = day, text = text, authorID = authorId, authorName = authorName,
            targetAuthorID = targetAuthorId, createdAt = now,
        )
        interactionFlow(code).value = current.copy(comments = current.comments.filterNot { it.id == id } + comment)
        RoomContentCache.saveInteractions(interactionFlow(code).value, dirFor(code), accountId)
        runCatching {
            roomsApi.putComment(
                id,
                CommentWrite(roomCode = code, day = day, text = text, authorName = authorName, targetAuthorID = targetAuthorId, createdAt = now),
            )
        }
    }

    suspend fun deleteComment(code: String, id: String) {
        val current = interactionFlow(code).value
        interactionFlow(code).value = current.copy(comments = current.comments.filterNot { it.id == id })
        RoomContentCache.saveInteractions(interactionFlow(code).value, dirFor(code), accountId)
        runCatching { roomsApi.deleteComment(id) }
    }

    suspend fun uploadClip(
        code: String, day: Int, authorId: String, authorName: String, file: File,
        recordedAtMillis: Long, overlayText: String?, captionsJson: String?, takeId: String? = null,
    ): Boolean = runCatching {
        roomsApi.uploadClip(code, day, authorId, authorName, file, recordedAtMillis, overlayText, captionsJson, takeId)
    }.isSuccess

    suspend fun patchCaption(clipId: String, overlayText: String?, captionsJson: String?) {
        runCatching { roomsApi.patchCaption(clipId, overlayText, captionsJson) }
    }
}

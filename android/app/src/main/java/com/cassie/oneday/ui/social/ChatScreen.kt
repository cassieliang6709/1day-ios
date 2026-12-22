package com.cassie.oneday.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cassie.oneday.ui.design.OneDayCanvas
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.cancel
import com.cassie.oneday.i18n.chatDeleteForEveryone
import com.cassie.oneday.i18n.chatDeleteMessage
import com.cassie.oneday.i18n.chatDeleteTitle
import com.cassie.oneday.i18n.chatErrorDelete
import com.cassie.oneday.i18n.chatErrorFetch
import com.cassie.oneday.i18n.chatErrorSend
import com.cassie.oneday.i18n.chatErrorTooLong
import com.cassie.oneday.i18n.chatSignInToJoin
import com.cassie.oneday.i18n.chatTitle
import com.cassie.oneday.i18n.defaultMemberName
import com.cassie.oneday.i18n.done
import com.cassie.oneday.i18n.retry
import com.cassie.oneday.i18n.thisMoment
import com.cassie.oneday.i18n.youLabel
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.ui.room.RoomClipViewer
import com.cassie.oneday.ui.room.RoomPeek
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ClipEventUi(val clip: ClipBody, val displayName: String, val isMine: Boolean, val momentTitle: String?)

sealed interface ChatItem { val id: String; val date: Long }
data class MsgItem(val entry: ChatEntry) : ChatItem {
    override val id = "message-${entry.id}"
    override val date = entry.message.createdAt
}
data class ClipItem(val event: ClipEventUi) : ChatItem {
    override val id = "clip-${event.clip.id}"
    override val date = event.clip.recordedAt
}

private fun mergeChatItems(entries: List<ChatEntry>, clips: List<ClipEventUi>): List<ChatItem> =
    (entries.map(::MsgItem) + clips.map(::ClipItem)).sortedWith(compareBy({ it.date }, { it.id }))

private const val TIME_BLOCK_MILLIS = 5 * 60 * 1000L

private fun authorKey(item: ChatItem, myId: String): String = when (item) {
    is MsgItem -> item.entry.message.authorId
    is ClipItem -> if (item.event.isMine) myId else item.event.clip.authorID
}

@Composable
fun ChatScreen(code: String, nav: NavController) {
    ChatConversation(code, moment = null, onDone = { nav.popBackStack() })
}

// iOS RoomChatView + RoomChatConversation. With a moment it's the comment thread for one clip
// (opened from the clip viewer): same room chat, composer pinned to "About: <moment>".
@Composable
fun ChatConversation(code: String, moment: Int?, onDone: () -> Unit, onOpenMoment: ((Int) -> Unit)? = null) {
    val session by OneDayApp.instance.account.session.collectAsState()
    OneDayCanvas(seed = 4) {
        Column(Modifier.fillMaxSize()) {
            // iOS RoomChatView's signed-out branch has no nav bar; its own Done is the only way out.
            if (session != null) ChatTopBar(onDone)
            if (session == null) {
                Column(
                    Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                ) {
                    Text(Strings.chatSignInToJoin, style = OneDayType.body, color = OneDay.colors.ink, textAlign = TextAlign.Center)
                    TextButton(onClick = onDone) { Text(Strings.done, color = OneDay.colors.brandText) }
                }
            } else {
                ChatBody(code, moment, onOpenMoment)
            }
        }
    }
}

@Composable
private fun ChatTopBar(onDone: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 16.dp)) {
        Text(
            Strings.chatTitle, style = OneDayType.headline, color = OneDay.colors.ink,
            modifier = Modifier.align(Alignment.Center),
        )
        Text(
            Strings.done, style = OneDayType.headline, color = OneDay.colors.brandText,
            modifier = Modifier.align(Alignment.CenterEnd).clickable(onClick = onDone).padding(vertical = 10.dp),
        )
    }
}

@Composable
private fun ChatBody(code: String, initialMoment: Int?, onOpenMoment: ((Int) -> Unit)?) {
    val myId = OneDayApp.instance.account.authorId.orEmpty()
    val myName by OneDayApp.instance.account.displayName.collectAsState()
    val chat = remember(code, myId) { ChatSession(code, myId) }
    val scope = rememberCoroutineScope()
    val room by RoomRepository.room(code).collectAsState()
    val roomClips by RoomRepository.clips(code).collectAsState()
    val members by RoomRepository.members(code).collectAsState()
    val avatars = remember(members) { members.associate { it.userId to it.avatarFile } }
    var moment by remember { mutableStateOf(initialMoment) }

    val clipEvents = remember(roomClips, room, myId) {
        val open = RoomPeek(roomClips, myId, LocalDate.now(), ZoneId.systemDefault()).visible(roomClips)
        open.map { clip ->
            val mine = clip.authorID == myId
            ClipEventUi(clip, if (mine) Strings.youLabel else clip.authorName, mine, momentTitle(room?.momentTitles, clip.day))
        }
    }
    fun momentLabel(day: Int) = momentTitle(room?.momentTitles, day) ?: Strings.thisMoment

    LaunchedEffect(code) {
        while (true) {
            chat.refresh()
            delay(10_000)
        }
    }

    val entries by chat.entries.collectAsState()
    val draft by chat.draft.collectAsState()
    val error by chat.error.collectAsState()
    val deletingIds by chat.deletingIds.collectAsState()
    val items = remember(entries, clipEvents) { mergeChatItems(entries, clipEvents) }
    val myLatestId = entries.lastOrNull { it.message.authorId == myId }?.id
    val others = remember(entries, myId) { entries.filter { it.message.authorId != myId }.map { it.message.authorId }.toSet() }

    var deletionCandidate by remember { mutableStateOf<String?>(null) }
    var playingClip by remember { mutableStateOf<ClipBody?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(items.size) { if (items.isNotEmpty()) listState.animateScrollToItem(items.size - 1) }

    fun startsBlock(i: Int) = i == 0 || items[i].date - items[i - 1].date > TIME_BLOCK_MILLIS
    fun startsRun(i: Int) = startsBlock(i) || authorKey(items[i - 1], myId) != authorKey(items[i], myId)
    fun namesAuthor(entry: ChatEntry): Boolean {
        if (entry.message.authorId == myId) return false
        val index = entries.indexOfFirst { it.id == entry.id }
        val earlier = entries.take(index.coerceAtLeast(0))
        if (earlier.none { it.message.authorId != myId }) return true
        if (others.size <= 1) return false
        return earlier.lastOrNull()?.message?.authorId != entry.message.authorId
    }

    Column(Modifier.fillMaxSize()) {
        if (error != null && error != ChatError.SEND) {
            Row(
                Modifier.fillMaxWidth().background(ChatAmber.copy(alpha = 0.16f)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(errorText(error), style = OneDayType.body.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium), color = OneDay.colors.ink)
                if (error == ChatError.FETCH) {
                    Text(
                        Strings.retry, style = OneDayType.body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = OneDay.colors.brandText, modifier = Modifier.clickable { scope.launch { chat.refresh() } },
                    )
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (startsBlock(index)) ChatTimeSeparator(item.date)
                    when (item) {
                        is MsgItem -> ChatBubble(
                            entry = item.entry,
                            mine = item.entry.message.authorId == myId,
                            avatarFile = avatars[item.entry.message.authorId],
                            namesAuthor = namesAuthor(item.entry),
                            startsRun = startsRun(index),
                            isMyLatest = item.entry.id == myLatestId,
                            deleting = deletingIds.contains(item.entry.id),
                            quoteLabel = ::momentLabel,
                            onOpenMoment = onOpenMoment,
                            onLongPress = { deletionCandidate = item.entry.id },
                            onRetry = { scope.launch { chat.retry(item.entry.id) } },
                        )
                        is ClipItem -> ChatClipRow(code, item.event) {
                            val open = onOpenMoment
                            if (open != null) open(item.event.clip.day)
                            else playingClip = item.event.clip
                        }
                    }
                }
            }
        }
        ChatComposer(
            draft = draft, canSend = chat.canSend, aboutLabel = moment?.let(::momentLabel),
            onClearAbout = { moment = null }, onDraftChange = chat::setDraft,
        ) {
            scope.launch { chat.send(myName.ifBlank { Strings.defaultMemberName }, moment) }
        }
    }

    deletionCandidate?.let { id ->
        AlertDialog(
            onDismissRequest = { deletionCandidate = null },
            title = { Text(Strings.chatDeleteTitle) },
            text = { Text(Strings.chatDeleteForEveryone) },
            confirmButton = {
                TextButton(onClick = { scope.launch { chat.delete(id) }; deletionCandidate = null }) {
                    Text(Strings.chatDeleteMessage, color = Color(0xFFE5484D))
                }
            },
            dismissButton = { TextButton(onClick = { deletionCandidate = null }) { Text(Strings.cancel) } },
        )
    }

    playingClip?.let { clip ->
        RoomClipViewer(code, clip, myId, momentTitle(room?.momentTitles, clip.day)) { playingClip = null }
    }
}

val ChatAmber = Color(0xFFB5610A)

private fun errorText(error: ChatError?): String = when (error) {
    ChatError.FETCH -> Strings.chatErrorFetch
    ChatError.SEND -> Strings.chatErrorSend
    ChatError.DELETE -> Strings.chatErrorDelete
    ChatError.TOO_LONG -> Strings.chatErrorTooLong(MAX_CHAT_LENGTH)
    null -> ""
}

const val MAX_CHAT_LENGTH = 2_000

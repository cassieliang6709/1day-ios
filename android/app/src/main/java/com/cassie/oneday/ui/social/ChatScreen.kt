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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.ui.room.RoomPeek
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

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

@Composable
fun ChatScreen(code: String, nav: NavController) {
    SignInGate(nav, Strings.pick("登录并加入房间后才能聊天。", "Sign in and join the room to chat.")) {
        ChatScreenBody(code, nav)
    }
}

@Composable
private fun ChatScreenBody(code: String, nav: NavController) {
    val myId = OneDayApp.instance.account.authorId.orEmpty()
    val myName by OneDayApp.instance.account.displayName.collectAsState()
    val session = remember(code, myId) { ChatSession(code, myId) }
    val scope = rememberCoroutineScope()

    var momentTitles by remember { mutableStateOf<String?>(null) }
    var clipEvents by remember { mutableStateOf<List<ClipEventUi>>(emptyList()) }

    LaunchedEffect(code) {
        momentTitles = runCatching { OneDayApp.instance.rooms.fetchRoom(code).momentTitles }.getOrNull()
        runCatching {
            val all = OneDayApp.instance.rooms.clips(code)
            val open = RoomPeek(all, myId, LocalDate.now(), ZoneId.systemDefault()).visible(all)
            clipEvents = open.map { clip ->
                val mine = clip.authorID == myId
                ClipEventUi(
                    clip = clip,
                    displayName = if (mine) Strings.pick("你", "You") else clip.authorName,
                    isMine = mine,
                    momentTitle = momentTitle(momentTitles, clip.day),
                )
            }
        }
    }
    LaunchedEffect(code) {
        while (true) {
            session.refresh()
            delay(10_000)
        }
    }

    val entries by session.entries.collectAsState()
    val draft by session.draft.collectAsState()
    val error by session.error.collectAsState()
    val deletingIds by session.deletingIds.collectAsState()
    val items = remember(entries, clipEvents) { mergeChatItems(entries, clipEvents) }

    var deletionCandidate by remember { mutableStateOf<String?>(null) }
    var playingFile by remember { mutableStateOf<File?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(items.size) {
        if (items.isNotEmpty()) listState.animateScrollToItem(items.size - 1)
    }

    Column(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.l, vertical = OneDaySpace.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(Strings.pick("聊天", "Chat"), style = OneDayType.headline, color = OneDay.colors.ink, modifier = Modifier.weight(1f))
            Text(
                Strings.pick("完成", "Done"), style = OneDayType.callout, color = OneDay.colors.brandText,
                modifier = Modifier.clickable { nav.popBackStack() },
            )
        }
        if (error != null && error != ChatError.SEND) {
            Row(Modifier.fillMaxWidth().background(OneDay.colors.surfaceSoft).padding(OneDaySpace.m), verticalAlignment = Alignment.CenterVertically) {
                Text(errorText(error), style = OneDayType.caption, color = OneDay.colors.ink, modifier = Modifier.weight(1f))
                if (error == ChatError.FETCH) {
                    Text(
                        Strings.pick("重试", "Retry"), style = OneDayType.caption, color = OneDay.colors.brandText,
                        modifier = Modifier.clickable { scope.launch { session.refresh() } },
                    )
                }
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(OneDaySpace.l),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                Column(Modifier.padding(bottom = OneDaySpace.m)) {
                    if (index == 0 || item.date - items[index - 1].date > 5 * 60 * 1000) {
                        TimeSeparator(item.date)
                    }
                    when (item) {
                        is MsgItem -> ChatBubble(
                            entry = item.entry, mine = item.entry.message.authorId == myId,
                            deleting = deletingIds.contains(item.entry.id), momentTitles = momentTitles,
                            onLongPress = { deletionCandidate = item.entry.id },
                            onRetry = { scope.launch { session.retry(item.entry.id) } },
                        )
                        is ClipItem -> ChatClipRow(item.event) {
                            scope.launch { playingFile = downloadClip("chat", item.event.clip) }
                        }
                    }
                }
            }
        }
        Composer(draft = draft, canSend = session.canSend, onDraftChange = session::setDraft) {
            scope.launch { session.send(myName.ifBlank { Strings.pick("朋友", "Friend") }, null) }
        }
    }

    deletionCandidate?.let { id ->
        AlertDialog(
            onDismissRequest = { deletionCandidate = null },
            title = { Text(Strings.pick("删除这条消息？", "Delete this message?")) },
            text = { Text(Strings.pick("大家那边也会删掉", "It'll be removed for everyone")) },
            confirmButton = {
                TextButton(onClick = { scope.launch { session.delete(id) }; deletionCandidate = null }) {
                    Text(Strings.pick("删除消息", "Delete message"), color = Color.Red)
                }
            },
            dismissButton = { TextButton(onClick = { deletionCandidate = null }) { Text(Strings.pick("取消", "Cancel")) } },
        )
    }

    playingFile?.let { file ->
        Dialog(onDismissRequest = { playingFile = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            FullscreenClipPlayer(file) { playingFile = null }
        }
    }
}

private fun errorText(error: ChatError?): String = when (error) {
    ChatError.FETCH -> Strings.pick("没连上", "Couldn't connect")
    ChatError.SEND -> Strings.pick("有消息没发出去，点它下面的重试", "A message didn't send. Tap Retry under it.")
    ChatError.DELETE -> Strings.pick("没删掉", "Couldn't delete")
    ChatError.TOO_LONG -> Strings.pick("最多 2000 字", "Messages max out at 2000 characters.")
    null -> ""
}

@Composable
private fun Composer(draft: String, canSend: Boolean, onDraftChange: (String) -> Unit, onSend: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().imePadding().background(OneDay.colors.surface)
            .padding(OneDaySpace.m),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(OneDaySpace.s),
    ) {
        OutlinedTextField(
            value = draft, onValueChange = onDraftChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(Strings.pick("发消息…", "Message…")) },
            shape = RoundedCornerShape(20.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = OneDay.colors.surface, unfocusedContainerColor = OneDay.colors.surface,
                focusedIndicatorColor = OneDay.colors.brand.copy(alpha = 0.3f), unfocusedIndicatorColor = OneDay.colors.hairline,
            ),
            textStyle = OneDayType.body.copy(color = OneDay.colors.ink),
        )
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(if (canSend) OneDay.colors.brandHorizontal else SolidColor(OneDay.colors.surfaceSoft))
                .clickable(enabled = canSend, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = Strings.pick("发送", "Send"), tint = if (canSend) OneDay.colors.onBrand else OneDay.colors.inkFaint)
        }
    }
}

@Composable
private fun TimeSeparator(millis: Long) {
    Text(
        formatDayTime(millis), style = OneDayType.micro, color = OneDay.colors.inkFaint,
        modifier = Modifier.fillMaxWidth().padding(vertical = OneDaySpace.xs), textAlign = TextAlign.Center,
    )
}

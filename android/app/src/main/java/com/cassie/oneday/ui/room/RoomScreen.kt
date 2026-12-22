package com.cassie.oneday.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Port of iOS StoryTimelineView's shared-room branch (StoryTimelineView+Room.swift), following
// DESIGN.md's 房间页 section: top bar, title row with month/today, week date strip, avatar row,
// a 3:4 clip grid for the selected day, and a chat composer at the bottom.
@Composable
fun RoomScreen(code: String, nav: NavController) {
    val account = OneDayApp.instance.account
    val session by account.session.collectAsState()
    val displayName by account.displayName.collectAsState()
    val signedIn = session != null
    val myId = account.authorId ?: "local"

    val room by RoomRepository.room(code).collectAsState()
    val clips by RoomRepository.clips(code).collectAsState()
    val members by RoomRepository.members(code).collectAsState()
    val interactions by RoomRepository.interactions(code).collectAsState()
    val scope = rememberCoroutineScope()

    var selectedDay by remember { mutableStateOf(LocalDate.now()) }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var monthOpen by remember { mutableStateOf(false) }
    var filterPerson by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    val poked = remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(code) {
        while (true) {
            RoomRepository.refreshRoom(code)
            delay(10_000)
        }
    }

    val zone = ZoneId.systemDefault()
    fun localDay(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val dayClips = remember(clips, selectedDay) { clips.filter { localDay(it.recordedAt) == selectedDay } }
    val columns = remember(dayClips, members, myId) { buildColumns(dayClips, members, myId) }
    val shownColumns = remember(columns, filterPerson) {
        filterPerson?.let { id -> columns.filter { it.id == id } } ?: columns
    }
    val today = LocalDate.now()
    val peek = remember(clips, myId, today) { RoomPeek(clips, myId, today, zone) }

    fun backToToday() {
        selectedDay = today; anchor = today; monthOpen = false; filterPerson = null
    }

    fun selectPerson(id: String) {
        val column = columns.firstOrNull { it.id == id }
        if (column == null || column.clips.isEmpty()) {
            nav.navigate(Routes.person(code, id))
        } else {
            filterPerson = if (filterPerson == id) null else id
        }
    }

    fun poke(targetId: String) {
        poked.value = poked.value + targetId
        scope.launch { RoomRepository.poke(code, myId, displayName, targetId) }
    }

    fun replyTarget(): ClipBody? =
        dayClips.filter { it.authorID != myId }.maxByOrNull { it.recordedAt }

    fun sendChat() {
        val text = draft.trim()
        if (text.isEmpty()) return
        val target = replyTarget()
        if (target != null) {
            scope.launch { RoomRepository.postComment(code, target.day, text, myId, displayName, target.authorID) }
            draft = ""
        } else {
            nav.navigate(Routes.chat(code))
        }
    }

    Column(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        RoomTopBar(
            title = room?.title.orEmpty(),
            onBack = { nav.popBackStack() },
            onMakeVlog = { nav.navigate(Routes.FILM) },
            onRetrySync = { scope.launch { RoomRepository.refreshRoom(code) } },
            monthLabel = monthLabel(anchor),
            monthOpen = monthOpen,
            onToggleMonth = { monthOpen = !monthOpen },
            showsToday = selectedDay != today,
            onToday = { backToToday() },
        )

        if (!signedIn) SignedOutLine(onSignIn = { nav.navigate(Routes.SIGN_IN) })

        Column(Modifier.padding(horizontal = 20.dp)) {
            RoomDateStrip(
                selected = selectedDay, anchor = anchor, expanded = monthOpen,
                hasClips = { d -> clips.any { localDay(it.recordedAt) == d } },
                onSelect = { selectedDay = it; filterPerson = null },
                onAnchorChange = { anchor = it },
            )

            Spacer(Modifier.height(10.dp))

            RoomPeopleRow(
                columns = columns, isToday = selectedDay == today, selected = filterPerson,
                hasPoked = { poked.value.contains(it) },
                onSelect = { selectPerson(it) },
                onOpenPerson = { nav.navigate(Routes.person(code, it)) },
                onFilmSelf = { nav.popBackStack() },
                onPoke = { poke(it) },
            )

            filterPerson?.let { personId ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        Strings.pick("看 TA 的全部 \u203A", "See all of theirs \u203A"),
                        style = OneDayType.callout, color = OneDay.colors.brandText,
                        modifier = Modifier.clickable { nav.navigate(Routes.person(code, personId)) }.padding(8.dp),
                    )
                }
            }
        }

        Box(Modifier.weight(1f).padding(horizontal = 20.dp, vertical = 6.dp)) {
            RoomClipGrid(
                code = code, columns = shownColumns, landscape = room?.orientation == "landscape", myId = myId,
                signedIn = signedIn, onSignIn = { nav.navigate(Routes.SIGN_IN) },
                onFilmSelf = { nav.popBackStack() },
                reactionsFor = { c -> interactions.reactions.filter { it.day == c.day && it.targetAuthorID == c.authorID } },
                latestCommentFor = { c ->
                    interactions.comments.filter { it.day == c.day && it.targetAuthorID == c.authorID }.maxByOrNull { it.createdAt }
                },
                onReact = { c, emoji ->
                    scope.launch { RoomRepository.setReaction(code, c.day, myId, displayName, c.authorID, emoji, true) }
                },
                onPoke = { poke(it) },
                hasPoked = { poked.value.contains(it) },
                isLocked = peek::isLocked,
            )
        }

        if (signedIn) {
            RoomBottomBar(
                draft = draft, onDraftChange = { draft = it },
                onSend = { sendChat() },
                onChat = { nav.navigate(Routes.chat(code)) },
            )
        }
    }
}

@Composable
private fun RoomTopBar(
    title: String, onBack: () -> Unit, onMakeVlog: () -> Unit, onRetrySync: () -> Unit,
    monthLabel: String, monthOpen: Boolean, onToggleMonth: () -> Unit, showsToday: Boolean, onToday: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Filled.ArrowBack, Strings.pick("返回", "Back"), onBack)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.height(38.dp).clip(CircleShape).background(OneDay.colors.brand)
                    .clickable(onClick = onMakeVlog).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Movie, null, Modifier.size(15.dp), tint = OneDay.colors.onBrand)
                Text(Strings.pick("做 vlog", "Make vlog"), style = OneDayType.callout, color = OneDay.colors.onBrand)
            }
            Spacer(Modifier.width(8.dp))
            Box {
                RoundIconButton(Icons.Filled.MoreVert, Strings.pick("更多", "More"), { menuOpen = true })
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(Strings.pick("重新同步", "Sync again")) },
                        onClick = { onRetrySync(); menuOpen = false },
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = OneDayType.title, color = OneDay.colors.ink, maxLines = 1, modifier = Modifier.weight(1f))
            if (showsToday) {
                Text(
                    Strings.pick("今天", "Today"), style = OneDayType.caption, color = OneDay.colors.brandText,
                    modifier = Modifier.clip(CircleShape).background(OneDay.colors.surfaceSoft).clickable(onClick = onToday)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                "$monthLabel \u2304", style = OneDayType.callout, color = OneDay.colors.brandText,
                modifier = Modifier.clickable(onClick = onToggleMonth).padding(8.dp),
            )
        }
    }
}

@Composable
private fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(OneDay.colors.surfaceSoft).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(18.dp), tint = OneDay.colors.ink) }
}

@Composable
private fun SignedOutLine(onSignIn: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp)).background(OneDay.colors.surface)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Lock, null, Modifier.size(14.dp), tint = OneDay.colors.inkFaint)
        Spacer(Modifier.width(10.dp))
        Text(
            Strings.pick("没登录，看不到朋友的片段", "Sign in to see your friends' clips"),
            style = OneDayType.caption, color = OneDay.colors.ink, modifier = Modifier.weight(1f),
        )
        Text(
            Strings.pick("登录", "Sign in"), style = OneDayType.caption, color = OneDay.colors.canvas,
            modifier = Modifier.clip(CircleShape).background(OneDay.colors.ink).clickable(onClick = onSignIn)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun RoomBottomBar(draft: String, onDraftChange: (String) -> Unit, onSend: () -> Unit, onChat: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(OneDay.colors.surface).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextField(
            value = draft, onValueChange = onDraftChange,
            placeholder = { Text(Strings.pick("说点什么…", "Say something…"), style = OneDayType.subhead) },
            textStyle = OneDayType.subhead,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = OneDay.colors.surfaceSoft, focusedContainerColor = OneDay.colors.surfaceSoft,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
            shape = CircleShape,
            modifier = Modifier.weight(1f).clip(CircleShape),
        )
        Text(
            Strings.pick("聊天", "Chat"), style = OneDayType.caption, color = OneDay.colors.brandText,
            modifier = Modifier.clickable(onClick = onChat).padding(horizontal = 6.dp, vertical = 12.dp),
        )
    }
}

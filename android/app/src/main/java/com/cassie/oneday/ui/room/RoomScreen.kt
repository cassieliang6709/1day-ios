package com.cassie.oneday.ui.room

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cassie.oneday.ui.design.OneDayCanvas
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.film.FilmSelectionHolder
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.sendTheCodeLater
import com.cassie.oneday.i18n.sendTheCodeNow
import com.cassie.oneday.i18n.sendTheCodeTitle
import com.cassie.oneday.i18n.shareMessageInvite
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.rooms.LeaveRoomDialog
import com.cassie.oneday.ui.rooms.RoomSeen
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.social.momentTitle
import com.cassie.oneday.ui.theme.OneDay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import com.cassie.oneday.ui.shell.openTab
import com.cassie.oneday.ui.shell.Tab
import com.cassie.oneday.ui.social.InviteCardContent
import com.cassie.oneday.ui.social.shareInviteCard

// iOS StoryTimelineView, shared-room branch (StoryTimelineView+Room.swift): nav bar and title row,
// date strip, people row with Invite, the day's frames (or a film-today slot), and the reply bar.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(code: String, nav: NavController) {
    val account = OneDayApp.instance.account
    val session by account.session.collectAsState()
    val displayName by account.displayName.collectAsState()
    val signedIn = session != null
    val myId = account.authorId ?: "local"
    val context = LocalContext.current

    val room by RoomRepository.room(code).collectAsState()
    val clips by RoomRepository.clips(code).collectAsState()
    val members by RoomRepository.members(code).collectAsState()
    val interactions by RoomRepository.interactions(code).collectAsState()
    val myAvatarVersion by OneDayApp.instance.avatar.version.collectAsState()
    val scope = rememberCoroutineScope()
    val colors = OneDay.colors

    val today = LocalDate.now()
    var selectedDay by rememberSaveable { mutableStateOf(today) }
    var anchor by rememberSaveable { mutableStateOf(today) }
    var monthOpen by rememberSaveable { mutableStateOf(false) }
    var filterPerson by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by rememberSaveable { mutableStateOf("") }
    var playing by remember { mutableStateOf<ClipBody?>(null) }
    var leaving by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }
    var pulling by remember { mutableStateOf(false) }
    var nudge by remember { mutableStateOf(false) }
    val poked = remember { mutableStateOf(setOf<String>()) }

    DisposableEffect(code) {
        RoomSeen.markSeen(code)
        onDispose { RoomSeen.markSeen(code) }
    }
    LaunchedEffect(code) {
        while (true) {
            syncing = true
            RoomRepository.refreshRoom(code)
            syncing = false
            // iOS only offers once the room exists and I can actually invite: signed in, nobody else yet.
            val offer = account.session.value != null && RoomRepository.room(code).value != null && members.size <= 1
            if (offer && RoomShareNudgeStore.shouldOffer(context, code)) {
                RoomShareNudgeStore.markOffered(context, code)
                nudge = true
            }
            delay(10_000)
        }
    }

    val zone = ZoneId.systemDefault()
    fun localDay(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val peek = remember(clips, myId, today) { RoomPeek(clips, myId, today, zone) }
    val dayClips = remember(clips, selectedDay) { clips.filter { localDay(it.recordedAt) == selectedDay } }
    val myAvatar = OneDayApp.instance.avatar.file.takeIf { myAvatarVersion != null }
    val columns = remember(dayClips, members, myId, myAvatar) {
        buildColumns(dayClips, members, myId).map { if (it.isMine) it.copy(avatarFile = myAvatar) else it }
    }
    val shownColumns = filterPerson?.let { id -> columns.filter { it.id == id } } ?: columns
    val filmedDays = remember(clips) { clips.map { localDay(it.recordedAt) }.toSet() }
    val isToday = selectedDay == today
    val showsBackToToday = !isToday || anchor != today

    fun backToToday() {
        selectedDay = today; anchor = today; monthOpen = false; filterPerson = null
    }
    fun poke(target: String) {
        poked.value = poked.value + target
        scope.launch { RoomRepository.poke(code, myId, displayName, target) }
    }
    // Android has no record-into-room camera: filming happens on the Camera tab and is sent here
    // from the review screen, so "film" returns to the tabs (see hand-over note for the lead).
    fun film() = nav.openTab(Tab.CAMERA)
    fun sendChat() {
        val text = draft.trim()
        if (text.isEmpty()) return
        val target = dayClips.filter { it.authorID != myId }.maxByOrNull { it.recordedAt }
        if (target == null) {
            nav.navigate(Routes.chat(code))
            return
        }
        scope.launch { RoomRepository.postComment(code, target.day, text, myId, displayName, target.authorID) }
        draft = ""
    }
    fun rename(title: String) { scope.launch { RoomRepository.renameRoom(code, title) } }
    fun share() {
        val r = room ?: return
        val text = Strings.shareMessageInvite(r.title, code)
        val card = InviteCardContent(r.title, code, displayName, myAvatar)
        scope.launch { shareInviteCard(context, card, text, colors) }
    }
    fun makeVlog() {
        FilmSelectionHolder.clips = peek.visible(dayClips).sortedBy { it.recordedAt }.mapNotNull { asLibraryClip(code, it, room) }
        FilmSelectionHolder.title = room?.title
        nav.navigate(Routes.FILM)
    }

    val actions = RoomFrameActions(
        myId = myId, signedOut = !signedIn,
        slotTitle = { momentTitle(room?.momentTitles, it) },
        onPlay = { playing = it }, onFilm = ::film, canFilm = isToday,
        reactionsFor = { c -> interactions.reactions.filter { it.day == c.day && it.targetAuthorID == c.authorID } },
        latestCommentFor = { c -> interactions.comments.filter { it.day == c.day && it.targetAuthorID == c.authorID }.maxByOrNull { it.createdAt } },
        onReact = { c, emoji -> scope.launch { RoomRepository.setReaction(code, c.day, myId, displayName, c.authorID, emoji, true) } },
        hasPoked = { it in poked.value }, onPoke = ::poke,
        onSignIn = { nav.navigate(Routes.SIGN_IN) },
        isLocked = peek::isLocked,
        onUnlock = { if (signedIn) film() else nav.navigate(Routes.SIGN_IN) },
        avatarFor = { id -> if (id == myId) myAvatar else members.firstOrNull { it.userId == id }?.avatarFile },
    )

    OneDayCanvas(seed = 2) {
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RoomNavBar(
                    canMakeVlog = peek.visible(dayClips).isNotEmpty(), syncFailed = false,
                    onBack = { nav.popBackStack() }, onMakeVlog = ::makeVlog,
                    onLeave = { leaving = true }, onRetrySync = { scope.launch { RoomRepository.refreshRoom(code) } },
                )
                RoomTitleRow(
                    title = room?.title.orEmpty(), syncing = syncing && room == null, showsToday = showsBackToToday,
                    monthLabel = monthLabel(anchor), monthOpen = monthOpen,
                    onToday = ::backToToday, onToggleMonth = { monthOpen = !monthOpen },
                    onRename = if (signedIn) ::rename else null,
                )
            }
            PullToRefreshBox(
                isRefreshing = pulling,
                onRefresh = {
                    pulling = true
                    scope.launch { RoomRepository.refreshRoom(code); pulling = false }
                },
                modifier = Modifier.weight(1f),
            ) {
                Column(
                    Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!signedIn) RoomSignedOutLine(onSignIn = { nav.navigate(Routes.SIGN_IN) })
                    RoomDateStrip(
                        selected = selectedDay, anchor = anchor, expanded = monthOpen,
                        hasClips = { it in filmedDays },
                        onSelect = { selectedDay = it; filterPerson = null; monthOpen = false },
                        onAnchorChange = { anchor = it },
                    )
                    RoomPeopleRow(
                        columns = columns, isToday = isToday, canFilm = isToday, signedOut = !signedIn,
                        selected = filterPerson, hasPoked = { it in poked.value },
                        onSelect = { id -> filterPerson = if (filterPerson == id) null else id },
                        onOpenPerson = { nav.navigate(Routes.person(code, it)) },
                        onFilm = ::film, onPoke = ::poke,
                        onInvite = if (room != null) ::share else null,
                    )
                    filterPerson?.let { id -> SeeAllLink { nav.navigate(Routes.person(code, id)) } }
                    if (everyoneFilmedToday(columns, today, zone)) EveryoneFilmedCard(::makeVlog)
                    if (dayClips.isEmpty()) {
                        if (isToday && signedIn) FilmTodaySlot(::film)
                        Spacer(Modifier.weight(1f))
                    } else {
                        RoomClipGrid(code, shownColumns, room?.orientation == "landscape", actions, Modifier.weight(1f))
                    }
                }
            }
            if (signedIn) {
                RoomChatBar(draft, { draft = it }, ::sendChat, onChat = {
                    nav.navigate(Routes.chat(code))
                })
            }
        }
    }

    playing?.let { clip ->
        RoomClipViewer(code, clip, myId, momentTitle(room?.momentTitles, clip.day)) { playing = null }
    }
    val current = room
    if (leaving && current != null) {
        LeaveRoomDialog(current, onDismiss = { leaving = false }, onLeft = { nav.popBackStack() })
    }
    if (nudge) {
        AlertDialog(
            onDismissRequest = { nudge = false },
            title = { Text(Strings.sendTheCodeTitle) },
            confirmButton = { TextButton(onClick = { nudge = false; share() }) { Text(Strings.sendTheCodeNow) } },
            dismissButton = { TextButton(onClick = { nudge = false }) { Text(Strings.sendTheCodeLater) } },
        )
    }
}

// iOS StoryTimelineView.everyoneFilmedToday: more than one person, and every one filmed today.
private fun everyoneFilmedToday(columns: List<RoomColumn>, today: LocalDate, zone: ZoneId): Boolean =
    columns.size > 1 && columns.all { c -> c.clips.any { Instant.ofEpochMilli(it.recordedAt).atZone(zone).toLocalDate() == today } }

// FilmScreen reads LocalClips from the personal library folder, so a room clip rides along as a
// path relative to that folder.
private fun asLibraryClip(code: String, clip: ClipBody, room: RoomBody?): LocalClip? {
    val file = RoomRepository.clipFile(code, clip)
    if (!file.exists()) return null
    val library = OneDayApp.instance.library.dir
    return LocalClip(
        id = clip.id, fileName = file.relativeTo(library).path, recordedAt = clip.recordedAt,
        captionsJson = clip.captionsJSON, overlayText = clip.overlayText,
        orientation = room?.orientation ?: "portrait",
    )
}

// iOS RoomShareNudge: offer to send the code once per room, while nobody else has joined.
private object RoomShareNudgeStore {
    private const val KEY = "room.shareNudge.offered"
    private fun prefs(context: Context) = context.getSharedPreferences("oneday.room", Context.MODE_PRIVATE)
    fun shouldOffer(context: Context, code: String) = code !in prefs(context).getStringSet(KEY, emptySet()).orEmpty()
    fun markOffered(context: Context, code: String) {
        val now = prefs(context).getStringSet(KEY, emptySet()).orEmpty() + code
        prefs(context).edit().putStringSet(KEY, now).apply()
    }
}

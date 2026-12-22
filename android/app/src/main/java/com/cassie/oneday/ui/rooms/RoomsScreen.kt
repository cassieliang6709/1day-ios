package com.cassie.oneday.ui.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cassie.oneday.ui.design.OneDayCanvas
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.rooms.ClipThumbnails
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.byTimeTitle
import com.cassie.oneday.i18n.cancel
import com.cassie.oneday.i18n.leaveRoom
import com.cassie.oneday.i18n.leaveRoomTitle
import com.cassie.oneday.i18n.leaveRoomWarning
import com.cassie.oneday.i18n.roomNobodyFilmed
import com.cassie.oneday.i18n.roomOfPeople
import com.cassie.oneday.i18n.surfacePlans
import com.cassie.oneday.i18n.youLabel
import com.cassie.oneday.model.Caption
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.social.JoinErrorAlert
import com.cassie.oneday.ui.social.JoinFailure
import com.cassie.oneday.ui.social.JoinInviteSheet
import com.cassie.oneday.ui.social.JoiningOverlay
import com.cassie.oneday.ui.social.joinRoomByCode
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

// iOS PlansHomeView, scope .friends: greeting, Rooms header with Join / New room, a signed-out
// banner, the "Mine" tile, then one portrait card per room sorted by its latest clip.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomsScreen(nav: NavController) {
    val account = OneDayApp.instance.account
    val session by account.session.collectAsState()
    val signedIn = session != null
    val rooms by RoomRepository.rooms.collectAsState()
    val seen by RoomSeen.seen.collectAsState()
    val scope = rememberCoroutineScope()
    var showJoin by remember { mutableStateOf(false) }
    var joinJob by remember { mutableStateOf<Job?>(null) }
    var joinError by remember { mutableStateOf<String?>(null) }
    var leaving by remember { mutableStateOf<RoomBody?>(null) }

    LaunchedEffect(signedIn) { if (signedIn) RoomRepository.refresh() }
    LaunchedEffect(rooms.map { it.code }) {
        rooms.forEach { r -> launch { RoomRepository.refreshRoom(r.code) } }
    }
    val latestByRoom = HashMap<String, ClipBody?>()
    for (room in rooms) {
        key(room.code) {
            latestByRoom[room.code] = RoomRepository.clips(room.code).collectAsState().value.maxByOrNull { it.recordedAt }
        }
    }
    val sorted = rooms.sortedByDescending { latestByRoom[it.code]?.recordedAt ?: it.startDate ?: 0L }

    fun whenSignedIn(action: () -> Unit) {
        if (signedIn) action() else nav.navigate(Routes.SIGN_IN)
    }

    fun startJoin(code: String) {
        joinJob = scope.launch {
            try {
                val room = joinRoomByCode(code)
                nav.navigate(Routes.room(room.code))
            } catch (e: CancellationException) {
                throw e
            } catch (e: JoinFailure) {
                joinError = e.userMessage
            } finally {
                joinJob = null
            }
        }
    }

    OneDayCanvas(seed = 0) {
        Box(Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp, top = 8.dp, bottom = OneDaySpace.tabBarClearance + 20.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(span = { GridItemSpan(2) }) { GreetingRow(onAvatar = { nav.navigate(Routes.SETTINGS) }) }
                item(span = { GridItemSpan(2) }) {
                    FriendsHeader(
                        onJoin = { whenSignedIn { showJoin = true } },
                        onNew = { whenSignedIn { nav.navigate(Routes.CREATE) } },
                    )
                }
                if (!signedIn && rooms.isNotEmpty()) {
                    item(span = { GridItemSpan(2) }) { SignedOutBanner(onSignIn = { nav.navigate(Routes.SIGN_IN) }) }
                }
                item { PersonalTile(onOpen = { nav.navigate(Routes.MINE) }) }
                items(sorted, key = { it.code }) { room ->
                    val latest = latestByRoom[room.code]
                    val mine = latest?.authorID == account.authorId
                    RoomCard(
                        room, latest, myAuthorId = account.authorId,
                        hasNew = RoomSeen.hasNew(seen[room.code], latest?.recordedAt, mine),
                        onOpen = { nav.navigate(Routes.room(room.code)) },
                        onLongPress = { leaving = room },
                    )
                }
                if (rooms.isEmpty()) item(span = { GridItemSpan(2) }) { FriendsEmptyState() }
            }
            if (joinJob != null) {
                JoiningOverlay(
                    onCancel = { joinJob?.cancel(); joinJob = null },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }

    if (showJoin) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showJoin = false },
            sheetState = sheet,
            dragHandle = null,
            containerColor = OneDay.colors.surface,
        ) {
            JoinInviteSheet(
                initialCode = "",
                onCancel = { showJoin = false },
                onJoin = { code ->
                    showJoin = false
                    startJoin(code)
                },
            )
        }
    }
    joinError?.let { JoinErrorAlert(it) { joinError = null } }
    leaving?.let { room -> LeaveRoomDialog(room, onDismiss = { leaving = null }) }
}

@Composable
fun LeaveRoomDialog(room: RoomBody, onDismiss: () -> Unit, onLeft: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.leaveRoomTitle(room.title)) },
        text = { Text(Strings.leaveRoomWarning) },
        confirmButton = {
            TextButton(onClick = {
                scope.launch(start = CoroutineStart.UNDISPATCHED) { RoomRepository.leaveRoom(room.code) }
                onDismiss()
                onLeft()
            }) { Text(Strings.leaveRoom, color = Color(0xFFE5484D)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.cancel) } },
    )
}

@Composable
private fun PersonalTile(onOpen: () -> Unit) {
    val library = OneDayApp.instance.library
    val clips by library.clips.collectAsState()
    val latest = clips.maxByOrNull { it.recordedAt }
    val thumb = rememberThumb(latest?.id) { latest?.let { library.file(it) } }
    val name by OneDayApp.instance.account.displayName.collectAsState()
    val avatar = OneDayApp.instance.avatar
    val avatarVersion by avatar.version.collectAsState()
    PortraitTile(
        thumb = thumb,
        title = Strings.surfacePlans,
        subtitle = latest?.let { latestLine(Strings.youLabel, it.recordedAt) } ?: Strings.roomNobodyFilmed,
        onClick = onOpen,
    ) {
        RoomAvatar(name.ifBlank { null }, avatar.file.takeIf { avatarVersion != null }, 30.dp)
    }
}

@Composable
private fun RoomCard(
    room: RoomBody,
    latest: ClipBody?,
    myAuthorId: String?,
    hasNew: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val members by RoomRepository.members(room.code).collectAsState()
    val thumb = rememberThumb(latest?.id) { latest?.let { RoomRepository.clipFile(room.code, it) } }
    val subtitle = latest?.let { c ->
        latestLine(if (c.authorID == myAuthorId) Strings.youLabel else c.authorName, c.recordedAt)
    } ?: Strings.roomNobodyFilmed
    val memberPairs = members.map { it.userId to it.displayName }
    val avatarFiles = members.associate { it.userId to it.avatarFile }
    val caption = latest?.let { Caption.firstText(Caption.fromCloud(it.captionsJSON, it.overlayText)) }
    PortraitTile(
        thumb = thumb,
        title = roomCardTitle(room, members.map { it.displayName }),
        subtitle = subtitle,
        caption = caption,
        hasNew = hasNew,
        onLongClick = onLongPress,
        onClick = onOpen,
    ) {
        RoomAvatarCluster(memberPairs, avatarFiles, you = myAuthorId)
    }
}

// iOS StoryRowCard.title: rooms still carrying the auto date title show who's in them instead.
private fun roomCardTitle(room: RoomBody, memberNames: List<String>): String {
    val named = memberNames.filter { it.isNotEmpty() }
    val start = room.startDate ?: return room.title
    if (named.isEmpty() || room.title != Strings.byTimeTitle(Date(start))) return room.title
    return Strings.roomOfPeople(named.take(3))
}

@Composable
private fun rememberThumb(key: String?, file: () -> File?): File? {
    var thumb by remember(key) { mutableStateOf<File?>(null) }
    LaunchedEffect(key) {
        val source = file()?.takeIf { it.exists() } ?: return@LaunchedEffect
        thumb = withContext(Dispatchers.IO) { ClipThumbnails.ensure(source) }
    }
    return thumb
}

// iOS PlansHomeView.latestLine: "You · 21:04" today, "Alex · Dec 3" on earlier days.
private fun latestLine(name: String, recordedAtMillis: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(recordedAtMillis).atZone(zone)
    val whenText = if (date.toLocalDate() == LocalDate.now(zone)) {
        date.format(DateTimeFormatter.ofPattern("HH:mm"))
    } else if (Strings.isChinese) {
        date.format(DateTimeFormatter.ofPattern("M月d日", Locale.SIMPLIFIED_CHINESE))
    } else {
        date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
    }
    return if (name.isBlank()) whenText else "$name · $whenText"
}

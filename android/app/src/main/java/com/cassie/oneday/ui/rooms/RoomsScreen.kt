package com.cassie.oneday.ui.rooms

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PersonAddAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.rooms.ClipThumbnails
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Android port of iOS PlansHomeView with scope .friends: greeting row, join/new-room header,
// a "我的" tile into the personal library, and one card per room the account belongs to.
@Composable
fun RoomsScreen(nav: NavController) {
    val account = OneDayApp.instance.account
    val session by account.session.collectAsState()
    val signedIn = session != null
    val rooms by RoomRepository.rooms.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(signedIn) { if (signedIn) RoomRepository.refresh() }
    LaunchedEffect(rooms.map { it.code }) {
        rooms.forEach { r -> launch { RoomRepository.refreshRoom(r.code) } }
    }

    fun requireSignIn(action: () -> Unit) {
        if (signedIn) action() else nav.navigate(Routes.SIGN_IN)
    }

    Box(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(2) }) { GreetingRow(onAvatar = { nav.navigate(Routes.SETTINGS) }) }
            item(span = { GridItemSpan(2) }) {
                FriendsHeader(
                    onJoin = { requireSignIn { nav.navigate(Routes.join(null)) } },
                    onNew = { requireSignIn { nav.navigate(Routes.CREATE) } },
                )
            }
            if (!signedIn) {
                item(span = { GridItemSpan(2) }) { SignedOutBanner(onSignIn = { nav.navigate(Routes.SIGN_IN) }) }
            }
            item { PersonalTile(onOpen = { nav.navigate(Routes.MINE) }) }
            items(rooms, key = { it.code }) { room ->
                RoomCard(room, myAuthorId = account.authorId, onOpen = { nav.navigate(Routes.room(room.code)) })
            }
            if (rooms.isEmpty()) item(span = { GridItemSpan(2) }) { FriendsEmptyState() }
        }
    }
}

@Composable
private fun GreetingRow(onAvatar: () -> Unit) {
    val account = OneDayApp.instance.account
    val name by account.displayName.collectAsState()
    val hour = remember { java.time.LocalDateTime.now().hour }
    val greeting = remember(name, hour) {
        val part = when (hour) {
            in 0..4 -> Strings.pick("夜深了", "Still up")
            in 5..11 -> Strings.pick("早上好", "Good morning")
            in 12..17 -> Strings.pick("下午好", "Good afternoon")
            else -> Strings.pick("晚上好", "Good evening")
        }
        if (name.isBlank()) part else Strings.pick("$part，$name", "$part, $name")
    }
    val dateline = remember {
        val now = java.time.LocalDate.now()
        val locale = if (Strings.isChinese) Locale.CHINA else Locale.US
        val pattern = if (Strings.isChinese) "M月d日 EEEE" else "EEE, MMM d"
        now.format(DateTimeFormatter.ofPattern(pattern, locale))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        val avatar = OneDayApp.instance.avatar
        val avatarVersion by avatar.version.collectAsState()
        val settingsLabel = Strings.pick("设置", "Settings")
        RoomAvatar(
            name.ifBlank { null }, avatar.file.takeIf { avatarVersion != null }, 42.dp,
            Modifier.semantics { contentDescription = settingsLabel }.clickable(onClick = onAvatar),
        )
        Column {
            Text(greeting, style = OneDayType.headline, color = OneDay.colors.ink, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(dateline, style = OneDayType.micro, color = OneDay.colors.inkSoft, maxLines = 1)
        }
    }
}

@Composable
private fun FriendsHeader(onJoin: () -> Unit, onNew: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(Strings.pick("房间", "Rooms"), style = OneDayType.title, color = OneDay.colors.ink)
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.height(34.dp).clip(CircleShape).background(OneDay.colors.surface)
                .border(1.dp, OneDay.colors.hairline, CircleShape).clickable(onClick = onJoin)
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.PersonAddAlt, null, Modifier.size(14.dp), tint = OneDay.colors.ink)
            Text(Strings.pick("加入", "Join"), style = OneDayType.caption, color = OneDay.colors.ink)
        }
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.height(34.dp).clip(CircleShape).background(OneDay.colors.brandGradient).clickable(onClick = onNew)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.Add, null, Modifier.size(14.dp), tint = OneDay.colors.onBrand)
            Text(Strings.pick("新建房间", "New room"), style = OneDayType.caption, color = OneDay.colors.onBrand)
        }
    }
}

@Composable
private fun SignedOutBanner(onSignIn: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(OneDay.colors.surface)
            .border(1.dp, OneDay.colors.hairline, RoundedCornerShape(18.dp))
            .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(Strings.pick("没登录", "Not signed in"), style = OneDayType.subhead, color = OneDay.colors.ink)
            Text(
                Strings.pick("朋友的新片段不会同步过来", "Friends' new clips won't come through"),
                style = OneDayType.caption, color = OneDay.colors.inkSoft,
            )
        }
        Row(
            Modifier.height(30.dp).clip(CircleShape).background(OneDay.colors.ink).clickable(onClick = onSignIn)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Text(Strings.pick("登录", "Sign in"), style = OneDayType.caption, color = OneDay.colors.canvas) }
    }
}

@Composable
private fun PersonalTile(onOpen: () -> Unit) {
    val library = OneDayApp.instance.library
    val clips by library.clips.collectAsState()
    val latest = clips.maxByOrNull { it.recordedAt }
    var thumb by remember(latest?.id) { mutableStateOf<File?>(null) }
    LaunchedEffect(latest?.id) {
        thumb = null
        val clip = latest ?: return@LaunchedEffect
        val file = library.file(clip)
        if (file.exists()) thumb = withContext(Dispatchers.IO) { ClipThumbnails.ensure(file) }
    }
    val subtitle = latest?.let { formatClipTime(it.recordedAt) } ?: Strings.pick("还没人拍", "Nobody's filmed yet")
    TileCard(title = Strings.pick("我的", "Mine"), subtitle = subtitle, thumb = thumb, onOpen = onOpen) {
        val name by OneDayApp.instance.account.displayName.collectAsState()
        RoomAvatar(name.ifBlank { null }, null, 30.dp)
    }
}

@Composable
private fun RoomCard(room: RoomBody, myAuthorId: String?, onOpen: () -> Unit) {
    val clips by RoomRepository.clips(room.code).collectAsState()
    val members by RoomRepository.members(room.code).collectAsState()
    val latest = clips.maxByOrNull { it.recordedAt }
    var thumb by remember(latest?.id) { mutableStateOf<File?>(null) }
    LaunchedEffect(latest?.id) {
        thumb = null
        val clip = latest ?: return@LaunchedEffect
        val file = RoomRepository.clipFile(room.code, clip)
        if (file.exists()) thumb = withContext(Dispatchers.IO) { ClipThumbnails.ensure(file) }
    }
    val subtitle = latest?.let { c ->
        val name = if (c.authorID == myAuthorId) Strings.pick("你", "You") else c.authorName
        val time = formatClipTime(c.recordedAt)
        if (name.isBlank()) time else "$name · $time"
    } ?: Strings.pick("还没人拍", "Nobody's filmed yet")
    val memberPairs = remember(members, room.ownerID, room.ownerName) {
        members.map { it.userId to it.displayName }.ifEmpty { listOf((room.ownerID ?: "") to room.ownerName) }
    }
    val avatarFiles = remember(members) { members.associate { it.userId to it.avatarFile } }

    TileCard(title = room.title, subtitle = subtitle, thumb = thumb, onOpen = onOpen) {
        RoomAvatarCluster(memberPairs, avatarFiles)
    }
}

@Composable
private fun TileCard(title: String, subtitle: String, thumb: File?, onOpen: () -> Unit, accessory: @Composable () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(20.dp)).background(OneDay.colors.surface)
            .border(1.dp, OneDay.colors.hairline, RoundedCornerShape(20.dp)).clickable(onClick = onOpen),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            if (thumb != null) {
                AsyncImage(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.fillMaxSize().background(OneDay.colors.brand.copy(alpha = 0.18f)))
            }
            Box(Modifier.align(Alignment.TopStart).padding(8.dp)) { accessory() }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(title, style = OneDayType.callout, color = OneDay.colors.ink, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, style = OneDayType.caption, color = OneDay.colors.inkSoft, maxLines = 1)
        }
    }
}

@Composable
private fun FriendsEmptyState() {
    val steps = if (Strings.isChinese) {
        listOf("点「新建房间」，把邀请码发给朋友", "朋友点「加入」，输入邀请码", "每个人拍的片段都会出现在房间里", "点「做 vlog」，把大家的片段拼成一支片")
    } else {
        listOf(
            "Tap \u201CNew room\u201D and send the code to friends", "Friends tap \u201CJoin\u201D and enter the code",
            "Everyone's clips show up in the room", "Tap \u201CMake vlog\u201D to put them into one film",
        )
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(Strings.pick("和朋友一起拍", "Film with friends"), style = OneDayType.subhead, color = OneDay.colors.ink)
        Spacer(Modifier.height(8.dp))
        steps.forEachIndexed { index, step ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text("${index + 1}. ", style = OneDayType.caption, color = OneDay.colors.inkSoft)
                Text(step, style = OneDayType.caption, color = OneDay.colors.inkSoft)
            }
        }
    }
}

private fun formatClipTime(recordedAtMillis: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(recordedAtMillis).atZone(zone)
    val today = java.time.LocalDate.now(zone)
    return if (date.toLocalDate() == today) {
        date.format(DateTimeFormatter.ofPattern("HH:mm"))
    } else if (Strings.isChinese) {
        date.format(DateTimeFormatter.ofPattern("M月d日"))
    } else {
        date.format(DateTimeFormatter.ofPattern("M/d"))
    }
}

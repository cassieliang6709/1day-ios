package com.cassie.oneday.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.Ids
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.ui.room.RoomClipViewer
import com.cassie.oneday.ui.room.RoomPeek
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.time.LocalDate
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.io.File
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.cassie.oneday.data.rooms.ClipThumbnails
import com.cassie.oneday.data.rooms.RoomRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.cassie.oneday.ui.rooms.RoomAvatar

@Composable
fun PersonScreen(code: String, authorId: String, nav: NavController) {
    SignInGate(nav, Strings.pick("登录后才能看房间里的片段。", "Sign in to see this room's clips.")) {
        PersonScreenBody(code, authorId, nav)
    }
}

@Composable
private fun PersonScreenBody(code: String, authorId: String, nav: NavController) {
    val myId = OneDayApp.instance.account.authorId.orEmpty()
    val myName by OneDayApp.instance.account.displayName.collectAsState()
    val scope = rememberCoroutineScope()
    val mine = authorId == myId

    var clips by remember { mutableStateOf<List<ClipBody>>(emptyList()) }
    var displayName by remember { mutableStateOf("") }
    var momentTitles by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var poked by remember { mutableStateOf(false) }
    var playingClip by remember { mutableStateOf<ClipBody?>(null) }
    val members by RoomRepository.members(code).collectAsState()
    val avatarFile = members.firstOrNull { it.userId == authorId }?.avatarFile

    LaunchedEffect(code, authorId) {
        loading = true
        runCatching {
            val room = OneDayApp.instance.rooms.fetchRoom(code)
            momentTitles = room.momentTitles
            val all = OneDayApp.instance.rooms.clips(code)
            val open = RoomPeek(all, myId, LocalDate.now(), ZoneId.systemDefault()).visible(all)
            clips = open.filter { it.authorID == authorId }.sortedBy { it.day }
            val member = OneDayApp.instance.rooms.members(code).firstOrNull { it.userID == authorId }
            displayName = if (mine) Strings.pick("你", "You") else (member?.displayName?.takeIf { it.isNotBlank() } ?: clips.firstOrNull()?.authorName.orEmpty())
        }
        loading = false
    }

    Box(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.l).padding(top = OneDaySpace.m, bottom = OneDaySpace.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(OneDay.colors.surfaceSoft)
                        .clickable { nav.popBackStack() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Strings.pick("返回", "Back"), tint = OneDay.colors.ink) }
            }
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = OneDay.colors.brand) }
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = OneDaySpace.xl)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RoomAvatar(displayName, avatarFile, 44.dp)
                        Spacer(Modifier.size(OneDaySpace.m))
                        Text(displayName, style = OneDayType.title, color = OneDay.colors.ink, modifier = Modifier.weight(1f))
                        if (!mine) {
                            PokeButton(poked = poked) {
                                poked = true
                                scope.launch {
                                    runCatching {
                                        OneDayApp.instance.rooms.poke(
                                            code, myId, myName.ifBlank { Strings.pick("朋友", "Friend") },
                                            authorId, Ids.dayStamp(LocalDate.now()),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.size(OneDaySpace.l))
                    if (clips.isEmpty()) {
                        Text(Strings.pick("这个人还没拍", "No clips yet"), style = OneDayType.body, color = OneDay.colors.inkSoft)
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = OneDaySpace.tabBarClearance),
                        ) {
                            items(clips, key = { it.id }) { clip ->
                                PersonClipTile(code, clip, momentTitle(momentTitles, clip.day)) {
                                    playingClip = clip
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    playingClip?.let { clip ->
        RoomClipViewer(code, clip, myId, momentTitle(momentTitles, clip.day)) { playingClip = null }
    }
}

@Composable
private fun PokeButton(poked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(OneDay.colors.surfaceSoft)
            .clickable(enabled = !poked, onClick = onClick)
            .padding(horizontal = OneDaySpace.m, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            if (poked) Icons.Filled.Check else Icons.Outlined.TouchApp, contentDescription = null,
            tint = if (poked) OneDay.colors.inkFaint else OneDay.colors.brandText, modifier = Modifier.size(16.dp),
        )
        Text(
            if (poked) Strings.pick("已拍一拍", "Poked") else Strings.pick("拍一拍", "Poke"),
            style = OneDayType.callout, color = if (poked) OneDay.colors.inkFaint else OneDay.colors.brandText,
        )
    }
}

@Composable
private fun PersonClipTile(code: String, clip: ClipBody, title: String?, onOpen: () -> Unit) {
    val cover by produceState<File?>(initialValue = null, clip.id) {
        value = withContext(Dispatchers.IO) {
            val cached = RoomRepository.clipFile(code, clip).takeIf { it.exists() }
            val video = cached ?: runCatching { downloadClip("person", clip) }.getOrNull()
            video?.let { runCatching { ClipThumbnails.ensure(it) }.getOrNull() }
        }
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            cover?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Icon(
            Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.align(Alignment.Center).size(28.dp),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            if (!isToday(clip.recordedAt)) {
                Text(formatDayTime(clip.recordedAt).substringBefore(" "), style = OneDayType.caption, color = Color.White.copy(alpha = 0.85f))
            }
            Text(formatClock(clip.recordedAt), style = OneDayType.headline, color = Color.White)
            title?.let { Text(it, style = OneDayType.caption, color = Color.White, maxLines = 1) }
        }
    }
}

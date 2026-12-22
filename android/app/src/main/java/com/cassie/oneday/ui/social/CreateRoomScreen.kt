package com.cassie.oneday.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.MemberWrite
import com.cassie.oneday.model.RoomBody
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.launch

@Composable
fun CreateRoomScreen(nav: NavController) {
    SignInGate(nav, Strings.pick("先登录才能建房间。", "Sign in first to create a room.")) {
        CreateRoomScreenBody(nav)
    }
}

@Composable
private fun CreateRoomScreenBody(nav: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = OneDay.colors
    var title by remember { mutableStateOf(Strings.pick("一起的日常", "Our everyday")) }
    var creating by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var created by remember { mutableStateOf<RoomBody?>(null) }

    val trimmed = title.trim()

    fun create() {
        if (trimmed.isEmpty() || creating) return
        creating = true
        errorText = null
        scope.launch {
            try {
                val ownerName = OneDayApp.instance.account.displayName.value.ifBlank { Strings.pick("朋友", "Friend") }
                val room = OneDayApp.instance.rooms.createRoom(trimmed, ownerName)
                OneDayApp.instance.rooms.writeMember(room.code, MemberWrite(displayName = ownerName, joinedAt = System.currentTimeMillis()))
                created = room
            } catch (e: Exception) {
                errorText = Strings.pick("房间没建起来，过一会儿再试一次。", "Couldn't create the room. Try again in a moment.")
            } finally {
                creating = false
            }
        }
    }

    val room = created
    if (room != null) {
        InviteCodeStep(
            room = room,
            onShare = {
                val account = OneDayApp.instance.account.displayName.value
                val avatar = OneDayApp.instance.avatar.let { a -> a.file.takeIf { a.version.value != null } }
                val card = InviteCardContent(room.title, room.code, account, avatar)
                scope.launch { shareInviteCard(context, card, inviteShareText(room.title, room.code), colors) }
            },
            onEnterRoom = { nav.navigate(Routes.room(room.code)) { popUpTo(Routes.TABS) { inclusive = false } } },
        )
        return
    }

    Column(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl, vertical = OneDaySpace.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                Strings.pick("取消", "Cancel"), style = OneDayType.callout, color = OneDay.colors.brandText,
                modifier = Modifier.clickable { nav.popBackStack() },
            )
        }
        Column(Modifier.fillMaxSize().padding(horizontal = OneDaySpace.xl)) {
            Text(Strings.pick("新建房间", "New room"), style = OneDayType.title, color = OneDay.colors.ink)
            Spacer(Modifier.size(OneDaySpace.xl))
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(Strings.pick("房间名字", "Room name")) },
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = OneDay.colors.surface, unfocusedContainerColor = OneDay.colors.surface,
                ),
            )
            errorText?.let {
                Text(it, style = OneDayType.caption, color = androidx.compose.ui.graphics.Color.Red, modifier = Modifier.padding(top = OneDaySpace.s))
            }
            Spacer(Modifier.weight(1f))
            Column(Modifier.navigationBarsPadding().padding(bottom = OneDaySpace.m)) {
                PrimaryActionButton(
                    text = if (creating) Strings.pick("正在建房间…", "Creating the room…") else Strings.pick("创建房间", "Create room"),
                    onClick = ::create, enabled = trimmed.isNotEmpty() && !creating,
                )
            }
        }
    }
}

@Composable
private fun InviteCodeStep(room: RoomBody, onShare: () -> Unit, onEnterRoom: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(OneDay.colors.canvas).padding(OneDaySpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(Strings.pick("把邀请码发给朋友", "Send the code to a friend"), style = OneDayType.title, color = OneDay.colors.ink)
        Spacer(Modifier.size(OneDaySpace.s))
        Text(room.title, style = OneDayType.subhead, color = OneDay.colors.inkSoft)
        Spacer(Modifier.size(OneDaySpace.xl))
        Text(
            room.code, style = OneDayType.title.copy(fontSize = 40.sp, fontWeight = FontWeight.Black),
            color = OneDay.colors.ink,
        )
        Spacer(Modifier.size(OneDaySpace.xxl))
        PrimaryActionButton(Strings.pick("发给朋友", "Share"), onClick = onShare)
        Spacer(Modifier.size(OneDaySpace.m))
        Text(
            Strings.pick("进入房间", "Enter room"), style = OneDayType.callout, color = OneDay.colors.brandText,
            modifier = Modifier.clickable(onClick = onEnterRoom).padding(OneDaySpace.m),
        )
    }
}

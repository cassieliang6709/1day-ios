package com.cassie.oneday.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.ApiFailure
import com.cassie.oneday.api.Ids
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.MemberWrite
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.launch

@Composable
fun JoinRoomScreen(code: String?, nav: NavController) {
    SignInGate(nav, Strings.pick("先登录才能加入房间。", "Sign in first to join a room.")) {
        JoinRoomScreenBody(code, nav)
    }
}

@Composable
private fun JoinRoomScreenBody(initialCode: String?, nav: NavController) {
    var input by remember { mutableStateOf(normalizeInviteInput(initialCode.orEmpty())) }
    var joining by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    val normalized = Ids.normalizeInvite(input)
    val isComplete = normalized != null

    fun join() {
        val code = normalized ?: return
        joining = true
        errorText = null
        scope.launch {
            try {
                val room = OneDayApp.instance.rooms.fetchRoom(code)
                val members = OneDayApp.instance.rooms.members(code)
                if (members.size >= Ids.ROOM_CAPACITY) {
                    errorText = Strings.pick("房间满了，最多 6 人", "This room is full (6 people max)")
                    joining = false
                    return@launch
                }
                val name = OneDayApp.instance.account.displayName.value.ifBlank { Strings.pick("朋友", "Friend") }
                OneDayApp.instance.rooms.writeMember(code, MemberWrite(displayName = name, joinedAt = System.currentTimeMillis()))
                nav.navigate(Routes.room(room.code)) { popUpTo(Routes.TABS) { inclusive = false } }
            } catch (e: ApiFailure.NotFound) {
                errorText = Strings.pick("没有这个邀请码的房间，请和朋友确认一下。", "No room with that code. Double-check it with your friend.")
            } catch (e: Exception) {
                errorText = Strings.pick("进不去这个房间，过一会儿再试一次。", "Couldn't join that room. Try again in a moment.")
            } finally {
                joining = false
            }
        }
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
            Spacer(Modifier.weight(1f))
            Text(
                Strings.pick("粘贴", "Paste"), style = OneDayType.callout, color = OneDay.colors.brandText,
                modifier = Modifier.clickable {
                    val pasted = clipboard.getText()?.text
                    val found = pasted?.let(::extractInviteCode)
                    if (found != null) {
                        input = found
                        errorText = null
                    } else {
                        errorText = Strings.pick("剪贴板里没有邀请码", "No invite code on the clipboard")
                    }
                },
            )
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = OneDaySpace.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            errorText?.let {
                Text(it, style = OneDayType.subhead, color = OneDay.colors.inkSoft, modifier = Modifier.padding(bottom = OneDaySpace.l))
            }
            Text(
                Strings.pick("输入邀请码", "Enter invite code"), style = OneDayType.title, color = OneDay.colors.ink,
                modifier = Modifier.padding(bottom = OneDaySpace.xl),
            )
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Box(contentAlignment = Alignment.Center) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (index in 0 until 6) {
                        CodeSlot(character = input.getOrNull(index)?.toString(), active = input.length == index)
                    }
                }
                BasicTextField(
                    value = input,
                    onValueChange = { value -> input = normalizeInviteInput(value) },
                    textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                    modifier = Modifier.fillMaxWidth().size(54.dp).focusRequester(focusRequester),
                )
            }
            Spacer(Modifier.size(OneDaySpace.m))
            Text(
                Strings.pick("可以直接粘贴整段邀请文字。", "Paste the whole invite if you have it."),
                style = OneDayType.caption, color = OneDay.colors.inkSoft,
            )
        }
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = OneDaySpace.xxl, vertical = OneDaySpace.m)) {
            PrimaryActionButton(
                text = if (joining) Strings.pick("加入中…", "Joining…") else Strings.pick("加入房间", "Join room"),
                onClick = ::join, enabled = isComplete && !joining,
            )
        }
    }
}

@Composable
private fun CodeSlot(character: String?, active: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(44.dp, 54.dp).clip(shape).background(OneDay.colors.surface)
            .border(if (active) 2.dp else 1.dp, if (active) OneDay.colors.brand else OneDay.colors.hairline, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            character ?: "", style = OneDayType.title.copy(fontWeight = FontWeight.Black), color = OneDay.colors.ink,
        )
    }
}

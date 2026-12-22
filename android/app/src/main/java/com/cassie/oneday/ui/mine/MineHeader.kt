package com.cassie.oneday.ui.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.cassie.oneday.data.AccountStore
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.CapsuleButton
import com.cassie.oneday.ui.design.IconBubble
import com.cassie.oneday.ui.design.TextActionButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.time.LocalDate

@Composable
fun MineBrowsingHeader(
    account: AccountStore, hasClips: Boolean, days: List<LocalDate>, onJumpToDay: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit, onStartSelecting: () -> Unit,
) {
    var showDayPicker by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OneDaySpace.m)) {
        AvatarBubble(account, onOpenSettings)
        Text(Strings.pick("我的", "Mine"), style = OneDayType.title, color = OneDay.colors.ink)
        Box(Modifier.weight(1f))
        IconBubble(Icons.Filled.CalendarMonth, Strings.pick("日历", "Calendar"), { showDayPicker = true })
        if (hasClips) {
            CapsuleButton(Strings.pick("做 vlog", "Make vlog"), onStartSelecting)
        }
    }
    if (showDayPicker) {
        DayJumpDialog(days, onDismiss = { showDayPicker = false }, onPick = { onJumpToDay(it); showDayPicker = false })
    }
}

@Composable
fun MineSelectingHeader(
    pickedCount: Int, isPicking: Boolean, onCancel: () -> Unit, onPickForMe: () -> Unit, onGenerate: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OneDaySpace.m),
    ) {
        TextActionButton(Strings.pick("取消", "Cancel"), onCancel)
        Box(Modifier.weight(1f))
        CapsuleButton(
            Strings.pick("帮我挑", "Pick for me"), onPickForMe,
            icon = Icons.Filled.AutoAwesome, loading = isPicking, enabled = !isPicking,
        )
        CapsuleButton(
            Strings.pick("生成 · $pickedCount 段", "Make · $pickedCount clips"), onGenerate,
            emphasized = true, enabled = pickedCount > 0,
        )
    }
}

// AccountStore has no AvatarStore yet (not built by this slice); initials stand in until one lands.
@Composable
private fun AvatarBubble(account: AccountStore, onClick: () -> Unit) {
    val name by account.displayName.collectAsState()
    val initial = name.trim().firstOrNull()?.uppercase() ?: "1"
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(OneDay.colors.brand.copy(alpha = 0.3f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(initial, style = OneDayType.headline, color = OneDay.colors.brandText) }
}

@Composable
private fun DayJumpDialog(days: List<LocalDate>, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(OneDayRadius.card))
                .background(OneDay.colors.surface).padding(OneDaySpace.l),
        ) {
            days.forEach { day ->
                Text(
                    if (day == LocalDate.now()) Strings.pick("今天", "Today") else day.toString(),
                    style = OneDayType.body, color = OneDay.colors.ink,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(day) }.padding(vertical = 12.dp),
                )
            }
        }
    }
}

package com.cassie.oneday.ui.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType

@Composable
fun FilmAdjustDialog(initialCaptions: Boolean, initialMusic: Boolean, onDismiss: () -> Unit, onApply: (Boolean, Boolean) -> Unit) {
    var captions by remember { mutableStateOf(initialCaptions) }
    var music by remember { mutableStateOf(initialMusic) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(OneDayRadius.card)).background(OneDay.colors.surface).padding(OneDaySpace.xl),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(OneDaySpace.l),
        ) {
            Text(Strings.pick("调整成片", "Adjust the film"), style = OneDayType.headline, color = OneDay.colors.ink)
            SwitchRow(Strings.pick("日期字幕", "Day captions"), captions) { captions = it }
            SwitchRow(Strings.pick("配乐", "Soundtrack"), music) { music = it }
            PrimaryActionButton(Strings.pick("好了", "Done"), { onApply(captions, music) })
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = OneDayType.body, color = OneDay.colors.ink)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun FilmReorderDialog(clips: List<LocalClip>, onDismiss: () -> Unit, onApply: (List<LocalClip>) -> Unit) {
    var order by remember { mutableStateOf(clips) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(OneDayRadius.card)).background(OneDay.colors.surface).padding(OneDaySpace.xl),
            verticalArrangement = Arrangement.spacedBy(OneDaySpace.s),
        ) {
            Text(Strings.pick("换顺序", "Reorder"), style = OneDayType.headline, color = OneDay.colors.ink)
            order.forEachIndexed { index, clip ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(clockTime(clip.recordedAt), style = OneDayType.body, color = OneDay.colors.ink, modifier = Modifier.weight(1f))
                    IconButton(onClick = { order = move(order, index, index - 1) }, enabled = index > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, Strings.pick("上移", "Move up"))
                    }
                    IconButton(onClick = { order = move(order, index, index + 1) }, enabled = index < order.lastIndex) {
                        Icon(Icons.Filled.KeyboardArrowDown, Strings.pick("下移", "Move down"))
                    }
                }
            }
            PrimaryActionButton(Strings.pick("好了", "Done"), { onApply(order) })
        }
    }
}

private fun move(list: List<LocalClip>, from: Int, to: Int): List<LocalClip> {
    if (to < 0 || to >= list.size) return list
    return list.toMutableList().apply { add(to, removeAt(from)) }
}

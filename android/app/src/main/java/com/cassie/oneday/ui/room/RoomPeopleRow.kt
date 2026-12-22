package com.cassie.oneday.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.rooms.RoomAvatar
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType

// Port of iOS RoomPeopleRow: one face per person, greyed out until they've filmed the selected
// day. Tap a filmed face to filter the grid to them (tap again to clear); tap an unfilmed face
// to jump straight to their person page; double-tap pokes someone who hasn't filmed today.
@Composable
fun RoomPeopleRow(
    columns: List<RoomColumn>,
    isToday: Boolean,
    selected: String?,
    hasPoked: (String) -> Boolean,
    onSelect: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onFilmSelf: () -> Unit,
    onPoke: (String) -> Unit,
) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        columns.forEach { column ->
            PersonCell(
                column = column, isToday = isToday, selected = selected == column.id,
                poked = hasPoked(column.id),
                onFilmSelf = onFilmSelf, onOpenPerson = onOpenPerson, onSelect = onSelect, onPoke = onPoke,
            )
        }
    }
}

@Composable
private fun PersonCell(
    column: RoomColumn,
    isToday: Boolean,
    selected: Boolean,
    poked: Boolean,
    onFilmSelf: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onSelect: (String) -> Unit,
    onPoke: (String) -> Unit,
) {
    val filmed = column.clips.isNotEmpty()
    val pokeable = isToday && !filmed && !column.isMine && !poked
    val label = if (poked) Strings.pick("已拍一拍", "Poked") else column.name

    Column(
        Modifier.widthIn(min = 50.dp)
            .combinedClickable(
                onClick = {
                    when {
                        column.isMine && isToday -> onFilmSelf()
                        filmed -> onSelect(column.id)
                        else -> onOpenPerson(column.id)
                    }
                },
                onDoubleClick = { if (pokeable) onPoke(column.id) },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            RoomAvatar(
                name = if (column.isMine) null else column.name,
                avatarFile = column.avatarFile,
                size = 40.dp,
                modifier = Modifier.alpha(if (filmed) 1f else 0.4f)
                    .border(if (filmed) (if (selected) 3.dp else 2.dp) else 0.dp, OneDay.colors.brand, CircleShape),
            )
            if (column.isMine && isToday) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(20.dp).border(2.dp, OneDay.colors.canvas, CircleShape)
                        .background(OneDay.colors.brand, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Add, null, Modifier.size(12.dp), tint = OneDay.colors.onBrand) }
            }
        }
        Text(label, style = OneDayType.caption, color = if (poked) OneDay.colors.inkFaint else OneDay.colors.inkSoft, maxLines = 1)
    }
}

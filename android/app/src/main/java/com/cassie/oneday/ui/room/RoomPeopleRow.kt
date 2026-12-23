package com.cassie.oneday.ui.room

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.inviteLabel
import com.cassie.oneday.i18n.roomFeedFilm
import com.cassie.oneday.i18n.roomPersonOnlyDay
import com.cassie.oneday.i18n.roomPersonSeeAll
import com.cassie.oneday.i18n.roomTilePoke
import com.cassie.oneday.i18n.roomTilePoked
import com.cassie.oneday.ui.rooms.RoomAvatar
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.launch

private val FaceSize = 40.dp

// iOS RoomPeopleRow: one face per person, faded until they've filmed the selected day. Tap a
// filmed face to show only them, an unfilmed one to open their page; double-tap or long-press
// pokes someone who hasn't filmed today. The invite cell sits at the end.
@Composable
fun RoomPeopleRow(
    columns: List<RoomColumn>,
    isToday: Boolean,
    canFilm: Boolean,
    signedOut: Boolean,
    selected: String?,
    hasPoked: (String) -> Boolean,
    onSelect: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onFilm: () -> Unit,
    onPoke: (String) -> Unit,
    onInvite: (() -> Unit)?,
) {
    var pokedNow by remember { mutableStateOf(setOf<String>()) }
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        columns.forEach { column ->
            val filmed = column.clips.isNotEmpty()
            if (column.isMine && isToday) {
                val label = Strings.roomFeedFilm
                Cell(
                    column, filmed, picked = selected == column.id, showsPlus = true, poked = false,
                    modifier = Modifier.clickable(enabled = canFilm, onClick = onFilm).semantics { contentDescription = label },
                )
            } else {
                val poked = column.id in pokedNow || (isToday && !filmed && hasPoked(column.id))
                val pokeable = isToday && !filmed && !signedOut && !poked
                OtherCell(
                    column, filmed, isToday, picked = selected == column.id, poked = poked, pokeable = pokeable,
                    onTap = { if (filmed) onSelect(column.id) else onOpenPerson(column.id) },
                    onSelect = { onSelect(column.id) }, onOpenAll = { onOpenPerson(column.id) },
                    onPoke = { onPoke(column.id); pokedNow = pokedNow + column.id },
                )
            }
        }
        if (onInvite != null) InviteCell(onInvite)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OtherCell(
    column: RoomColumn, filmed: Boolean, isToday: Boolean, picked: Boolean, poked: Boolean, pokeable: Boolean,
    onTap: () -> Unit, onSelect: () -> Unit, onOpenAll: () -> Unit, onPoke: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    fun poke() {
        onPoke()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            shake.animateTo(8f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMediumLow))
            shake.animateTo(0f, spring())
        }
    }
    Box {
        Cell(
            column, filmed, picked, showsPlus = false, poked = poked,
            modifier = Modifier.rotate(shake.value)
                .semantics { contentDescription = column.name; selected = picked }
                .combinedClickable(
                    onClick = onTap,
                    onDoubleClick = if (pokeable) ({ poke() }) else null,
                    onLongClick = { menuOpen = true },
                ),
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (filmed) {
                DropdownMenuItem(
                    text = { Text(Strings.roomPersonOnlyDay(isToday)) },
                    leadingIcon = { Icon(Icons.Filled.Visibility, null) },
                    onClick = { onSelect(); menuOpen = false },
                )
            }
            DropdownMenuItem(
                text = { Text(Strings.roomPersonSeeAll) },
                leadingIcon = { Icon(Icons.Filled.GridView, null) },
                onClick = { onOpenAll(); menuOpen = false },
            )
            if (pokeable) {
                DropdownMenuItem(
                    text = { Text(Strings.roomTilePoke) },
                    leadingIcon = { Icon(Icons.Filled.TouchApp, null) },
                    onClick = { poke(); menuOpen = false },
                )
            }
        }
    }
}

@Composable
private fun Cell(column: RoomColumn, filmed: Boolean, picked: Boolean, showsPlus: Boolean, poked: Boolean, modifier: Modifier) {
    Column(
        modifier.widthIn(min = 50.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            val ring = if (!filmed) 0.dp else if (picked) 3.5.dp else 2.dp
            Box(
                Modifier.border(ring, OneDay.colors.brand, CircleShape).padding(4.dp),
            ) {
                RoomAvatar(
                    name = if (column.isMine) null else column.name, avatarFile = column.avatarFile, size = FaceSize,
                    modifier = Modifier.alpha(if (filmed) 1f else 0.4f), isYou = column.isMine,
                )
            }
            if (showsPlus) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(OneDay.colors.brand)
                        .border(2.dp, OneDay.colors.canvas, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Add, null, Modifier.size(11.dp), tint = OneDay.colors.onBrand) }
            }
        }
        Text(
            if (poked) Strings.roomTilePoked else column.name, style = OneDayType.caption, maxLines = 1,
            color = if (poked) OneDay.colors.inkFaint else OneDay.colors.inkSoft,
        )
    }
}

// iOS RoomPeopleRow.addCell: dashed "+" face labelled Invite.
@Composable
private fun InviteCell(onInvite: () -> Unit) {
    val label = Strings.inviteLabel
    val faint = OneDay.colors.inkFaint
    Column(
        Modifier.widthIn(min = 50.dp).clickable(onClick = onInvite),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.padding(4.dp).size(FaceSize).drawBehind {
                val w = 1.5.dp.toPx()
                drawCircle(
                    faint, radius = size.minDimension / 2 - w / 2,
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Add, null, Modifier.size(20.dp), tint = OneDay.colors.brandText) }
        Text(label, style = OneDayType.caption, color = OneDay.colors.inkSoft, maxLines = 1)
    }
}

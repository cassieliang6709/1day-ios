package com.cassie.oneday.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.back
import com.cassie.oneday.i18n.chatLabel
import com.cassie.oneday.i18n.chatSayPlaceholder
import com.cassie.oneday.i18n.dayMakeVlog
import com.cassie.oneday.i18n.everyoneFilmedToday
import com.cassie.oneday.i18n.leaveRoom
import com.cassie.oneday.i18n.moreLabel
import com.cassie.oneday.i18n.retrySync
import com.cassie.oneday.i18n.roomFeedFilm
import com.cassie.oneday.i18n.roomPersonSeeAll
import com.cassie.oneday.i18n.signIn
import com.cassie.oneday.i18n.signedOutRoomBody
import com.cassie.oneday.i18n.todayLabel
import com.cassie.oneday.i18n.watchTheFilm
import com.cassie.oneday.ui.rooms.glassSurface
import com.cassie.oneday.ui.rooms.oneDayGlow
import com.cassie.oneday.ui.rooms.oneDaySoftShadow
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDayType

// iOS StoryTimelineView.navBar (room): back bubble, Make vlog, the ⋯ menu with a butter dot
// when the last sync failed.
@Composable
fun RoomNavBar(
    canMakeVlog: Boolean,
    syncFailed: Boolean,
    onBack: () -> Unit,
    onMakeVlog: () -> Unit,
    onLeave: () -> Unit,
    onRetrySync: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MaterialBubble(Icons.AutoMirrored.Filled.ArrowBackIos, Strings.back, onBack)
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.height(38.dp).alpha(if (canMakeVlog) 1f else 0.45f).clip(CircleShape).background(OneDay.colors.brand)
                .clickable(enabled = canMakeVlog, onClick = onMakeVlog).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.Movie, null, Modifier.size(16.dp), tint = OneDay.colors.onBrand)
            Text(Strings.dayMakeVlog, style = OneDayType.callout, color = OneDay.colors.onBrand)
        }
        var menuOpen by remember { mutableStateOf(false) }
        Box {
            MaterialBubble(Icons.Filled.MoreHoriz, Strings.moreLabel, { menuOpen = true }, showsDot = syncFailed)
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(Strings.leaveRoom, color = Color(0xFFE5484D)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = Color(0xFFE5484D)) },
                    onClick = { menuOpen = false; onLeave() },
                )
                if (syncFailed) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(Strings.retrySync) },
                        leadingIcon = { Icon(Icons.Filled.Refresh, null) },
                        onClick = { menuOpen = false; onRetrySync() },
                    )
                }
            }
        }
    }
}

// iOS IconBubble: 38 pt frosted circle, white rim, soft shadow, 44 pt hit target.
@Composable
private fun MaterialBubble(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, showsDot: Boolean = false) {
    Box(Modifier.size(44.dp).clickable(onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(38.dp).oneDaySoftShadow(CircleShape, 0.5f).clip(CircleShape)
                .background(OneDay.colors.surface.copy(alpha = 0.86f)).border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(16.dp), tint = OneDay.colors.ink) }
        if (showsDot) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(9.dp).clip(CircleShape)
                    .background(Color(0xFFFFCE73)).border(1.5.dp, OneDay.colors.canvas, CircleShape),
            )
        }
    }
}

// iOS roomTitleRow: 24 pt heavy title, a Today pill once you've wandered off, month toggle.
@Composable
fun RoomTitleRow(title: String, syncing: Boolean, showsToday: Boolean, monthLabel: String, monthOpen: Boolean, onToday: () -> Unit, onToggleMonth: () -> Unit) {
    Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title, color = OneDay.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = OneDayType.title.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.weight(1f, fill = false),
            )
            if (syncing) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), color = OneDay.colors.brand, strokeWidth = 2.dp)
            }
        }
        if (showsToday) {
            Text(
                Strings.todayLabel, style = OneDayType.caption, color = OneDay.colors.brandText,
                modifier = Modifier.clip(CircleShape).background(OneDay.colors.surfaceSoft).clickable(onClick = onToday)
                    .defaultMinSize(minHeight = 30.dp).padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
        Row(
            Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onToggleMonth),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(monthLabel, style = OneDayType.callout, color = OneDay.colors.brandText)
            Icon(
                if (monthOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null,
                Modifier.size(16.dp), tint = OneDay.colors.brandText,
            )
        }
    }
}

@Composable
fun RoomSignedOutLine(onSignIn: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glassSurface(16.dp).padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Lock, null, Modifier.size(14.dp), tint = OneDay.colors.inkFaint)
        Text(
            Strings.signedOutRoomBody, color = OneDay.colors.ink, modifier = Modifier.weight(1f),
            style = OneDayType.body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        )
        Text(
            Strings.signIn, color = Color.White,
            style = OneDayType.body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.clip(CircleShape).background(Color.Black).clickable(onClick = onSignIn)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

@Composable
fun SeeAllLink(onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Row(
            Modifier.defaultMinSize(minHeight = 32.dp).clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(Strings.roomPersonSeeAll, style = OneDayType.callout, color = OneDay.colors.brandText)
            Icon(Icons.Filled.ChevronRight, null, Modifier.size(14.dp), tint = OneDay.colors.brandText)
        }
    }
}

// iOS FilmReadyCard with the "Everyone filmed today" eyebrow.
@Composable
fun EveryoneFilmedCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(OneDayRadius.card)
    Row(
        Modifier.fillMaxWidth().oneDayGlow(shape).clip(shape).background(OneDay.colors.brandGradient)
            .clickable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
                .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Movie, null, Modifier.size(24.dp), tint = Color.White) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                Strings.everyoneFilmedToday.uppercase(), color = Color.White.copy(alpha = 0.85f), maxLines = 1,
                style = OneDayType.micro.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp),
            )
            Text(
                Strings.watchTheFilm, color = Color.White, maxLines = 2,
                style = OneDayType.title.copy(fontSize = 21.sp, fontWeight = FontWeight.ExtraBold),
            )
        }
        Icon(Icons.Filled.ChevronRight, null, Modifier.size(18.dp), tint = OneDay.colors.onBrand.copy(alpha = 0.9f))
    }
}

// iOS filmTodaySlot: a dashed empty frame with "Film a clip" when nobody filmed today yet.
@Composable
fun FilmTodaySlot(onFilm: () -> Unit) {
    val dash = Color(0xFF38B6FF).copy(alpha = 0.55f)
    val radius = OneDayRadius.card
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 220.dp).clip(RoundedCornerShape(radius))
            .background(OneDay.colors.surfaceSoft.copy(alpha = 0.45f))
            .drawBehind {
                val w = 1.5.dp.toPx()
                drawRoundRect(
                    dash, cornerRadius = CornerRadius(radius.toPx()),
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                )
            }
            .clickable(onClick = onFilm),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.CameraAlt, null, Modifier.size(18.dp), tint = OneDay.colors.brandText)
        Spacer(Modifier.width(8.dp))
        Text(Strings.roomFeedFilm, style = OneDayType.headline, color = OneDay.colors.brandText)
    }
}

// iOS roomChatBar: "Say something…" replies to the latest friend clip of the day; Chat opens the room chat.
@Composable
fun RoomChatBar(draft: String, onDraftChange: (String) -> Unit, onSend: () -> Unit, onChat: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(OneDay.colors.surface.copy(alpha = 0.94f)).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicTextField(
            value = draft, onValueChange = onDraftChange, singleLine = true,
            textStyle = OneDayType.subhead.copy(color = OneDay.colors.ink),
            cursorBrush = SolidColor(OneDay.colors.brand),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 40.dp).clip(CircleShape).background(OneDay.colors.surfaceSoft),
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                    if (draft.isEmpty()) Text(Strings.chatSayPlaceholder, style = OneDayType.subhead, color = OneDay.colors.inkFaint)
                    inner()
                }
            },
        )
        Box(Modifier.size(44.dp).clickable(onClick = onChat), contentAlignment = Alignment.Center) {
            Text(Strings.chatLabel, style = OneDayType.caption, color = OneDay.colors.brandText)
        }
    }
}

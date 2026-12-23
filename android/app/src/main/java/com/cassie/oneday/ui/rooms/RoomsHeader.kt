package com.cassie.oneday.ui.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.oneDaySoftShadow
import com.cassie.oneday.ui.design.oneDayGlow
import com.cassie.oneday.ui.design.glassSurface
import com.cassie.oneday.i18n.enterInviteCode
import com.cassie.oneday.i18n.greeting
import com.cassie.oneday.i18n.joinShort
import com.cassie.oneday.i18n.newRoomRow
import com.cassie.oneday.i18n.roomsGuideSteps
import com.cassie.oneday.i18n.roomsGuideTitle
import com.cassie.oneday.i18n.settings
import com.cassie.oneday.i18n.signIn
import com.cassie.oneday.i18n.signedOutRoomsBody
import com.cassie.oneday.i18n.signedOutRoomsTitle
import com.cassie.oneday.i18n.surfaceFriends
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// iOS PlansHomeView.greetingRow: avatar opens Settings; greeting 16.5 heavy over the dateline.
@Composable
fun GreetingRow(onAvatar: () -> Unit) {
    val account = OneDayApp.instance.account
    val name by account.displayName.collectAsState()
    val avatar = OneDayApp.instance.avatar
    val avatarVersion by avatar.version.collectAsState()
    val greeting = Strings.greeting(name.ifBlank { null }, LocalDateTime.now().hour)
    val settingsLabel = Strings.settings
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoomAvatar(
            name.ifBlank { null }, avatar.file.takeIf { avatarVersion != null }, 42.dp,
            Modifier.clip(CircleShape).clickable(onClick = onAvatar).semantics { contentDescription = settingsLabel },
        )
        Spacer(Modifier.width(11.dp))
        Column {
            Text(
                greeting, color = OneDay.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = OneDayType.headline.copy(fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                homeDateLine(LocalDate.now()), color = OneDay.colors.inkSoft, maxLines = 1,
                style = OneDayType.micro.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

// iOS HomeHeaderSummary: abbreviated month, day, abbreviated weekday ("12月23日 周三" / "Wed, Dec 23").
fun homeDateLine(date: LocalDate): String {
    val chinese = Strings.isChinese
    val pattern = if (chinese) "M月d日 EEE" else "EEE, MMM d"
    return date.format(DateTimeFormatter.ofPattern(pattern, if (chinese) Locale.SIMPLIFIED_CHINESE else Locale.US))
}

@Composable
fun FriendsHeader(onJoin: () -> Unit, onNew: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            Strings.surfaceFriends, color = OneDay.colors.ink,
            style = OneDayType.title.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold),
        )
        Spacer(Modifier.weight(1f).width(6.dp))
        val joinLabel = Strings.enterInviteCode
        Row(
            Modifier.oneDaySoftShadow(CircleShape, 0.5f).clip(CircleShape).background(OneDay.colors.surface)
                .border(1.dp, OneDay.colors.hairline, CircleShape).clickable(onClick = onJoin)
                .clearAndSetSemantics { contentDescription = joinLabel }
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.GroupAdd, null, Modifier.size(15.dp), tint = OneDay.colors.ink)
            Text(Strings.joinShort, style = HeaderButtonText, color = OneDay.colors.ink, maxLines = 1)
        }
        Spacer(Modifier.width(11.dp))
        Row(
            Modifier.oneDayGlow(CircleShape, strength = 0.5f).clip(CircleShape).background(OneDay.colors.brandHorizontal)
                .clickable(onClick = onNew).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.Add, null, Modifier.size(15.dp), tint = OneDay.colors.onBrand)
            Text(Strings.newRoomRow, style = HeaderButtonText, color = OneDay.colors.onBrand, maxLines = 1)
        }
    }
}

private val HeaderButtonText = OneDayType.caption.copy(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)

@Composable
fun SignedOutBanner(onSignIn: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(18.dp)).padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                Strings.signedOutRoomsTitle, color = OneDay.colors.ink,
                style = OneDayType.subhead.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
            )
            Text(
                Strings.signedOutRoomsBody, color = OneDay.colors.inkSoft,
                style = OneDayType.caption.copy(fontWeight = FontWeight.Medium),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            Strings.signIn, color = Color.White,
            style = OneDayType.caption.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.clip(CircleShape).background(Color.Black).clickable(onClick = onSignIn)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun FriendsEmptyState() {
    val steps = Strings.roomsGuideSteps
    val spoken = remember(steps) { (listOf(Strings.roomsGuideTitle) + steps).joinToString("\n") }
    Column(
        Modifier.fillMaxWidth().padding(top = OneDaySpace.s).clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(OneDaySpace.s),
    ) {
        Text(Strings.roomsGuideTitle, style = OneDayType.subhead, color = OneDay.colors.ink)
        steps.forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(OneDaySpace.s)) {
                Text("${index + 1}.", style = OneDayType.caption, color = OneDay.colors.inkSoft)
                Text(step, style = OneDayType.caption, color = OneDay.colors.inkSoft)
            }
        }
    }
}

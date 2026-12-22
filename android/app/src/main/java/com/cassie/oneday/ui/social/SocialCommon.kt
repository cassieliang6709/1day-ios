package com.cassie.oneday.ui.social

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// 这几个屏幕都要求登录才能用房间接口（评论、成员、片段都带鉴权），没登录就提示去登录。
@Composable
fun SignInGate(nav: NavController, message: String, content: @Composable () -> Unit) {
    val session by OneDayApp.instance.account.session.collectAsState()
    if (session == null) {
        Column(
            Modifier.fillMaxSize().background(OneDay.colors.canvas).padding(OneDaySpace.xxl),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(message, style = OneDayType.body, color = OneDay.colors.inkSoft, textAlign = TextAlign.Center)
            Spacer(Modifier.size(OneDaySpace.xl))
            PrimaryActionButton(Strings.pick("去登录", "Sign in"), onClick = { nav.navigate(Routes.SIGN_IN) })
        }
    } else {
        content()
    }
}

// iOS Identity.tint(for:) 按作者名哈希取色；这里简化成同样思路的固定色板，保证同一个名字颜色稳定。
private val TintPalette = listOf(
    Color(0xFFE0735C), Color(0xFF5CA8E0), Color(0xFF5CC296), Color(0xFFC79B4B),
    Color(0xFF9B7FE0), Color(0xFFE05C9B), Color(0xFF4BAFC7), Color(0xFFA3B35C),
)

fun identityTint(name: String): Color {
    if (name.isEmpty()) return TintPalette[0]
    val hash = name.fold(0) { acc, c -> acc * 31 + c.code }
    return TintPalette[hash.mod(TintPalette.size)]
}

@Composable
fun AvatarDot(name: String, size: Dp, modifier: Modifier = Modifier) {
    val initial = name.trim().firstOrNull()?.uppercase() ?: "?"
    Box(
        modifier.size(size).clip(CircleShape).background(identityTint(name).copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, style = OneDayType.caption, color = identityTint(name))
    }
}

private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun formatClock(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(clockFormatter)

private val dayFormatter = DateTimeFormatter.ofPattern("M/d HH:mm")

fun formatDayTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(dayFormatter)

fun isToday(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate() == Instant.now().atZone(zone).toLocalDate()

// 房间的 momentTitles 存成按换行拼起来的字符串（workers/api/src/rooms.js 的 moment_titles 列）。
fun momentTitle(momentTitles: String?, day: Int): String? {
    val list = momentTitles?.split("\n") ?: return null
    return list.getOrNull(day - 1)?.takeIf { it.isNotBlank() }
}

// iOS InviteCode.extract(from:)：整段邀请文字里找一串 6 位邀请码字符。
private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

// 和 Ids.normalizeInvite 用同一张字母表（去掉 I/O/0/1 这些容易认错的字符），供输入框边打字边过滤。
fun normalizeInviteInput(raw: String): String =
    raw.uppercase().filter { it in INVITE_ALPHABET }.take(6)

fun extractInviteCode(text: String): String? {
    val upper = text.uppercase()
    var run = StringBuilder()
    fun flush(): String? {
        val candidate = run.toString()
        run = StringBuilder()
        return candidate.takeIf { it.length == 6 && it.all { c -> c in INVITE_ALPHABET } }
    }
    for (ch in upper + " ") {
        if (ch.isLetterOrDigit() && ch.code < 128) {
            run.append(ch)
        } else {
            flush()?.let { return it }
        }
    }
    return null
}

fun shareInviteIntent(text: String): Intent =
    Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }

fun inviteShareText(title: String, code: String): String =
    Strings.pick(
        "来 1Day 和我一起拍「$title」。邀请码 $code\noneday://join?code=$code",
        "Film \u201c$title\u201d with me on 1Day. Code $code\noneday://join?code=$code",
    )

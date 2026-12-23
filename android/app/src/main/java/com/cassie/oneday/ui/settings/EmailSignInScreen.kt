package com.cassie.oneday.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.EmailAuthFailure
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.cancel
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.design.CodeSlot
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val RESEND_GAP_SECONDS = 60

@Composable
fun EmailSignInScreen(nav: NavController) {
    EmailSignInContent(
        onCancel = { nav.popBackStack() },
        onSignedIn = {
            nav.popBackStack()
            if (nav.currentDestination?.route == Routes.SIGN_IN) nav.popBackStack()
        },
    )
}

@Composable
fun EmailSignInContent(onCancel: () -> Unit, onSignedIn: () -> Unit) {
    val scope = rememberCoroutineScope()
    val auth = OneDayApp.instance.emailAuth
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var sentTo by remember { mutableStateOf<String?>(null) }
    var waitSeconds by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(waitSeconds) {
        if (waitSeconds > 0) {
            delay(1000)
            waitSeconds -= 1
        }
    }

    fun send(address: String) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                auth.start(address, Strings.isChinese)
                sentTo = address
                code = ""
                waitSeconds = RESEND_GAP_SECONDS
            } catch (e: EmailAuthFailure) {
                if (e is EmailAuthFailure.TooSoon) waitSeconds = e.retryAfterSeconds
                error = message(e)
            } finally {
                busy = false
            }
        }
    }

    fun verify(address: String, digits: String) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                auth.verify(address, digits)
                onSignedIn()
            } catch (e: EmailAuthFailure) {
                code = ""
                error = message(e)
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(OneDay.colors.canvas).statusBarsPadding().navigationBarsPadding().imePadding()) {
        EmailTopBar(onCancel = onCancel)
        Column(
            Modifier.padding(horizontal = OneDaySpace.xl).padding(top = OneDaySpace.l),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OneDaySpace.xl),
        ) {
            val target = sentTo
            if (target == null) {
                EmailAddressStep(email, busy, onChange = { email = it }, onSend = { send(email.trim()) })
            } else {
                EmailCodeStep(
                    email = target, code = code, waitSeconds = waitSeconds, busy = busy,
                    onChange = { typed ->
                        code = typed.filter { it in '0'..'9' }.take(6)
                        if (code.length == 6) verify(target, code)
                    },
                    onResend = { send(target) },
                    onChangeEmail = { sentTo = null; code = ""; error = null },
                )
            }
            error?.let { Text(it, style = OneDayType.caption, color = Color.Red, textAlign = TextAlign.Center) }
        }
    }
}

// iOS shows this as a sheet: inline title, Cancel on the leading side.
@Composable
private fun EmailTopBar(onCancel: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                .clickable(onClick = onCancel).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text(Strings.cancel, color = OneDay.colors.brandText, fontSize = 17.sp) }
        Text(
            Strings.pick("用邮箱登录", "Continue with email"), color = OneDay.colors.ink, fontSize = 17.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Composable
private fun EmailAddressStep(email: String, busy: Boolean, onChange: (String) -> Unit, onSend: () -> Unit) {
    val canSend = email.trim().contains('@')
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val shape = RoundedCornerShape(OneDayRadius.chip)
    Column(verticalArrangement = Arrangement.spacedBy(OneDaySpace.l)) {
        BasicTextField(
            value = email,
            onValueChange = onChange,
            singleLine = true,
            textStyle = OneDayType.body.copy(color = OneDay.colors.ink),
            cursorBrush = SolidColor(OneDay.colors.brand),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
            modifier = Modifier.fillMaxWidth().height(52.dp).focusRequester(focus),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxSize().clip(shape).background(OneDay.colors.surface)
                        .border(1.dp, OneDay.colors.hairline, shape).padding(horizontal = OneDaySpace.l),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (email.isEmpty()) {
                        Text(Strings.pick("邮箱地址", "Email address"), style = OneDayType.body, color = OneDay.colors.inkFaint)
                    }
                    inner()
                }
            },
        )
        PrimaryActionButton(
            text = if (busy) Strings.pick("发送中…", "Sending…") else Strings.pick("发送验证码", "Send code"),
            onClick = onSend,
            enabled = canSend && !busy,
        )
    }
}

@Composable
private fun EmailCodeStep(
    email: String, code: String, waitSeconds: Int, busy: Boolean,
    onChange: (String) -> Unit, onResend: () -> Unit, onChangeEmail: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val label = Strings.pick("6 位验证码", "6-digit code")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OneDaySpace.l)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
            Text(Strings.pick("输入验证码", "Enter the code"), style = OneDayType.headline, color = OneDay.colors.ink)
            Text(
                Strings.pick("已发到 $email", "Sent to $email"),
                style = OneDayType.subhead, color = OneDay.colors.inkSoft, textAlign = TextAlign.Center,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.clickable(remember { MutableInteractionSource() }, null) { focus.requestFocus() },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(OneDaySpace.s)) {
                for (index in 0 until 6) CodeSlot(code.getOrNull(index)?.toString(), active = code.length == index)
            }
            BasicTextField(
                value = code,
                onValueChange = onChange,
                enabled = !busy,
                singleLine = true,
                textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                cursorBrush = SolidColor(Color.Transparent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                modifier = Modifier.width(OneDaySpace.s * 5 + 44.dp * 6).height(54.dp).focusRequester(focus)
                    .semantics { contentDescription = label },
            )
        }
        if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = OneDay.colors.inkSoft, strokeWidth = 2.dp)
        Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            val waiting = waitSeconds > 0
            Text(
                if (waiting) Strings.pick("$waitSeconds 秒后可重新发送", "Resend in ${waitSeconds}s") else Strings.pick("重新发送", "Resend"),
                style = OneDayType.callout, color = OneDay.colors.brandText,
                modifier = Modifier.alpha(if (waiting || busy) 0.4f else 1f).clickable(enabled = !waiting && !busy, onClick = onResend),
            )
            Spacer(Modifier.weight(1f))
            Text(
                Strings.pick("换个邮箱", "Change email"), style = OneDayType.callout, color = OneDay.colors.brandText,
                modifier = Modifier.clickable(onClick = onChangeEmail),
            )
        }
    }
}

private fun message(failure: EmailAuthFailure): String = when (failure) {
    EmailAuthFailure.BadEmail -> Strings.pick("邮箱地址不对，检查一下", "That email doesn't look right")
    is EmailAuthFailure.TooSoon -> Strings.pick(
        "${failure.retryAfterSeconds} 秒后再试", "Try again in ${failure.retryAfterSeconds}s",
    )
    EmailAuthFailure.TooMany -> Strings.pick("试的次数太多了，明天再来", "Too many tries. Try again tomorrow")
    is EmailAuthFailure.WrongCode -> if (failure.attemptsLeft > 0) {
        Strings.pick("验证码不对，还能试 ${failure.attemptsLeft} 次", "Wrong code. ${failure.attemptsLeft} tries left")
    } else {
        Strings.pick("验证码不对", "Wrong code")
    }
    EmailAuthFailure.Expired -> Strings.pick("验证码过期了，重新发送一个", "Code expired. Send a new one")
    EmailAuthFailure.Unavailable -> Strings.pick("连不上服务器，检查一下网络再试", "Can't connect. Check your connection and try again")
}

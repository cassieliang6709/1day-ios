package com.cassie.oneday.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.navigation.NavController
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.EmailAuthFailure
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.IconBubble
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.design.TextActionButton
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val RESEND_GAP_SECONDS = 60

@Composable
fun EmailSignInScreen(nav: NavController) {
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
                nav.popBackStack()
                if (nav.currentDestination?.route == Routes.SIGN_IN) nav.popBackStack()
            } catch (e: EmailAuthFailure) {
                code = ""
                error = message(e)
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(OneDay.colors.canvas).navigationBarsPadding().imePadding()
            .padding(horizontal = OneDaySpace.xl, vertical = OneDaySpace.l),
    ) {
        IconBubble(Icons.AutoMirrored.Filled.ArrowBack, Strings.pick("返回", "Back"), onClick = {
            if (sentTo != null) sentTo = null else nav.popBackStack()
        })
        Spacer(Modifier.height(OneDaySpace.xl))

        val target = sentTo
        if (target == null) {
            Text(Strings.pick("用邮箱登录", "Continue with email"), style = OneDayType.title, color = OneDay.colors.ink)
            Spacer(Modifier.height(OneDaySpace.l))
            EmailField(
                value = email,
                onChange = { email = it.trim() },
                placeholder = Strings.pick("邮箱地址", "Email address"),
                keyboardType = KeyboardType.Email,
                onDone = { if (email.isNotEmpty()) send(email) },
            )
            Spacer(Modifier.height(OneDaySpace.l))
            ErrorLine(error)
            PrimaryActionButton(
                text = if (busy) Strings.pick("发送中…", "Sending…") else Strings.pick("发送验证码", "Send code"),
                onClick = { send(email) },
                enabled = email.contains('@') && !busy,
            )
        } else {
            Text(Strings.pick("输入验证码", "Enter the code"), style = OneDayType.title, color = OneDay.colors.ink)
            Spacer(Modifier.height(OneDaySpace.s))
            Text(
                Strings.pick("已发送到 $target", "Sent to $target"),
                style = OneDayType.subhead, color = OneDay.colors.inkSoft,
            )
            Spacer(Modifier.height(OneDaySpace.l))
            EmailField(
                value = code,
                onChange = { typed ->
                    code = typed.filter(Char::isDigit).take(6)
                    if (code.length == 6) verify(target, code)
                },
                placeholder = "000000",
                keyboardType = KeyboardType.NumberPassword,
                onDone = { if (code.length == 6) verify(target, code) },
                centered = true,
            )
            Spacer(Modifier.height(OneDaySpace.l))
            ErrorLine(error)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextActionButton(Strings.pick("换个邮箱", "Change email"), onClick = { sentTo = null; error = null })
                Spacer(Modifier.weight(1f))
                if (waitSeconds > 0) {
                    Text(
                        Strings.pick("${waitSeconds} 秒后可重发", "Resend in ${waitSeconds}s"),
                        style = OneDayType.subhead, color = OneDay.colors.inkFaint,
                    )
                } else {
                    TextActionButton(Strings.pick("重新发送", "Resend"), onClick = { send(target) })
                }
            }
        }
    }
}

@Composable
private fun EmailField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    onDone: () -> Unit,
    centered: Boolean = false,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(keyboardType) { focus.requestFocus() }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = {
            Text(placeholder, modifier = Modifier.fillMaxWidth(), textAlign = if (centered) TextAlign.Center else TextAlign.Start)
        },
        singleLine = true,
        textStyle = if (centered) OneDayType.title.copy(textAlign = TextAlign.Center) else OneDayType.body,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = TextFieldDefaults.colors(
            unfocusedContainerColor = OneDay.colors.surface,
            focusedContainerColor = OneDay.colors.surface,
        ),
        shape = RoundedCornerShape(50),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}

@Composable
private fun ErrorLine(text: String?) {
    if (text == null) return
    Text(text, style = OneDayType.caption, color = Color.Red, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(OneDaySpace.s))
}

private fun message(failure: EmailAuthFailure): String = when (failure) {
    EmailAuthFailure.BadEmail -> Strings.pick("邮箱格式不对", "That email doesn't look right")
    is EmailAuthFailure.TooSoon -> Strings.pick(
        "${failure.retryAfterSeconds} 秒后再试", "Try again in ${failure.retryAfterSeconds}s",
    )
    EmailAuthFailure.TooMany -> Strings.pick("今天发太多次了，明天再试", "Too many codes today. Try tomorrow.")
    is EmailAuthFailure.WrongCode -> if (failure.attemptsLeft <= 0) {
        Strings.pick("试太多次了，重新发送一个", "Too many tries. Send a new code.")
    } else Strings.pick(
        "验证码不对，还能试 ${failure.attemptsLeft} 次", "Wrong code. ${failure.attemptsLeft} tries left.",
    )
    EmailAuthFailure.Expired -> Strings.pick("验证码过期了，重新发送一个", "That code expired. Send a new one.")
    EmailAuthFailure.Unavailable -> Strings.pick("连不上，稍后再试", "Can't connect. Try again later.")
}

package com.cassie.oneday.ui.social

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.cancel
import com.cassie.oneday.i18n.enterInviteCode
import com.cassie.oneday.i18n.inviteCodeFormatHint
import com.cassie.oneday.i18n.inviteCodeLabel
import com.cassie.oneday.i18n.joinRoomButton
import com.cassie.oneday.i18n.noCodeOnClipboard
import com.cassie.oneday.i18n.paste
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType

// iOS JoinInviteSheet: Cancel · grabber · Paste on top, envelope badge + big title, six code
// slots over an invisible text field, hint line, and the join button pinned to the bottom.
@Composable
fun JoinInviteSheet(initialCode: String, onCancel: () -> Unit, onJoin: (String) -> Unit) {
    var code by remember { mutableStateOf(normalizeInviteInput(initialCode)) }
    var pasteFailed by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val complete = code.length == 6
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(OneDay.colors.surface, OneDay.colors.surfaceSoft.copy(alpha = 0.85f))))
            .imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 26.dp, end = 26.dp, top = 22.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopBarText(Strings.cancel, onCancel)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(42.dp, 5.dp).clip(CircleShape).background(OneDay.colors.inkSoft.copy(alpha = 0.18f)))
            Spacer(Modifier.weight(1f))
            TopBarText(Strings.paste) {
                val found = clipboard.getText()?.text?.let(::extractInviteCode)
                if (found != null) {
                    code = found
                    pasteFailed = false
                } else {
                    pasteFailed = true
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            AnimatedVisibility(pasteFailed, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    Strings.noCodeOnClipboard, color = OneDay.colors.inkSoft,
                    style = OneDayType.caption.copy(fontSize = 13.sp),
                )
            }
            Header()
            CodeEntry(code, focus, onChange = { code = normalizeInviteInput(it) }, onSubmit = { if (complete) onJoin(code) })
            Spacer(Modifier.height(16.dp))
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 26.dp, end = 26.dp, top = 8.dp, bottom = 10.dp)) {
            PrimaryActionButton(Strings.joinRoomButton, onClick = { onJoin(code) }, enabled = complete)
        }
    }
}

@Composable
private fun TopBarText(text: String, onClick: () -> Unit) {
    Text(
        text, style = OneDayType.headline.copy(fontWeight = FontWeight.SemiBold), color = OneDay.colors.brandText,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 6.dp),
    )
}

@Composable
private fun Header() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val shape = RoundedCornerShape(24.dp)
        Box(
            Modifier.size(86.dp, 70.dp)
                .shadow(10.dp, shape, ambientColor = OneDay.colors.brand.copy(alpha = 0.15f), spotColor = OneDay.colors.brand.copy(alpha = 0.15f))
                .clip(shape).background(OneDay.colors.surface.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Drafts, null, Modifier.size(32.dp), tint = OneDay.colors.brandText)
        }
        Text(
            Strings.enterInviteCode, color = OneDay.colors.ink, textAlign = TextAlign.Center,
            style = OneDayType.title.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold),
        )
    }
}

@Composable
private fun CodeEntry(code: String, focus: FocusRequester, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val label = Strings.inviteCodeLabel
        val spoken = code.toList().joinToString(" ")
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.clickable(remember { MutableInteractionSource() }, null) { focus.requestFocus() },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (index in 0 until 6) CodeSlot(code.getOrNull(index)?.toString(), active = code.length == index)
            }
            BasicTextField(
                value = code,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                cursorBrush = Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                modifier = Modifier.width(7.dp * 5 + 44.dp * 6).height(54.dp).focusRequester(focus)
                    .semantics { contentDescription = label; stateDescription = spoken },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.ContentPaste, null, Modifier.size(14.dp), tint = OneDay.colors.inkSoft)
            Text(
                Strings.inviteCodeFormatHint, color = OneDay.colors.inkSoft, textAlign = TextAlign.Center,
                style = OneDayType.caption.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Composable
internal fun CodeSlot(character: String?, active: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(44.dp, 54.dp)
            .shadow(4.dp, shape, ambientColor = Color.Black.copy(alpha = 0.04f), spotColor = Color.Black.copy(alpha = 0.04f))
            .clip(shape).background(OneDay.colors.surface.copy(alpha = 0.94f))
            .border(
                if (active) 2.dp else 1.dp,
                if (active) OneDay.colors.brand else OneDay.colors.inkSoft.copy(alpha = 0.35f), shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            character ?: "", color = OneDay.colors.ink,
            style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 22.sp, fontWeight = FontWeight.Black),
        )
    }
}

package com.cassie.oneday.ui.room

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.roomNamePlaceholder
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType

// iOS TimelineHeader with onRename: the old default titles count as unnamed, so they show the
// placeholder and start the editor empty.
private val UNNAMED_TITLES = setOf("Live With Me", "和我过一天")

// Tap the title to rename in place; Done or tapping away ends editing, and only a non-empty name is kept.
@Composable
fun RoomTitleText(title: String, onRename: ((String) -> Unit)?, modifier: Modifier = Modifier) {
    val style = OneDayType.title.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    val named = title.isNotBlank() && title !in UNNAMED_TITLES
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    if (onRename != null && editing) {
        val focus = remember { FocusRequester() }
        var hadFocus by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { focus.requestFocus() }
        fun finish() {
            draft.trim().takeIf { it.isNotEmpty() }?.let(onRename)
            editing = false
        }
        BasicTextField(
            value = draft,
            onValueChange = { draft = it },
            singleLine = true,
            textStyle = style.copy(color = OneDay.colors.ink),
            cursorBrush = SolidColor(OneDay.colors.brand),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { finish() }),
            modifier = modifier.focusRequester(focus).onFocusChanged {
                if (hadFocus && !it.isFocused) editing = false
                hadFocus = it.isFocused
            },
            decorationBox = { inner ->
                if (draft.isEmpty()) Text(Strings.roomNamePlaceholder, style = style, color = OneDay.colors.inkFaint, maxLines = 1)
                inner()
            },
        )
        return
    }

    val tap = if (onRename != null) {
        Modifier.clickable { draft = if (named) title else ""; editing = true }
    } else {
        Modifier
    }
    Text(
        if (named || onRename == null) title else Strings.roomNamePlaceholder,
        color = if (named || onRename == null) OneDay.colors.ink else OneDay.colors.inkFaint,
        maxLines = 1, overflow = TextOverflow.Ellipsis, style = style, modifier = modifier.then(tap),
    )
}

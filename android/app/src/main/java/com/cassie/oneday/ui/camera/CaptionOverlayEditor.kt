package com.cassie.oneday.ui.camera

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.addCaption

// Ports ios/AISetlog/Views/Record/CaptionEditors.swift's CaptionOverlayEditor: the caption is typed
// directly onto the picture, centred at 43 % of the height, at most 40 characters on two lines.
@Composable
fun CaptionOverlayEditor(text: String, onTextChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = minOf(maxOf(minOf(maxWidth.value / 360f, maxHeight.value / 570f), 0.62f), 1f)
        val boxWidth = maxWidth * 0.76f
        val boxHeight = (82 * scale).dp
        val style = TextStyle(
            color = Color.White,
            fontSize = (22 * scale).sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            shadow = with(LocalDensity.current) {
                Shadow(Color.Black.copy(alpha = 0.28f), Offset(0f, (2 * scale).dp.toPx()), (5 * scale).dp.toPx())
            },
        )
        Box(
            Modifier
                .size(boxWidth, boxHeight)
                .offset(x = (maxWidth - boxWidth) / 2, y = maxHeight * 0.43f - boxHeight / 2),
            contentAlignment = Alignment.Center,
        ) {
            BasicTextField(
                value = text,
                onValueChange = { onTextChange(it.take(MAX_CAPTION)) },
                textStyle = style,
                maxLines = 2,
                cursorBrush = SolidColor(CaptionCursor),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.padding(horizontal = (14 * scale).dp).onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.Center) {
                        if (text.isEmpty()) {
                            Text(
                                Strings.addCaption,
                                style = style.copy(color = Color.White.copy(alpha = if (focused) 0.32f else 0.42f), shadow = null),
                            )
                        }
                        inner()
                    }
                },
            )
        }
    }
}

private const val MAX_CAPTION = 40

// Color.oneDayCyan on the cream skin.
private val CaptionCursor = Color(0xFFFFB86B)

package com.cassie.oneday.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.ui.design.oneDaySoftShadow
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.Caption
import com.cassie.oneday.model.CaptionSticker
import kotlin.math.min

// Ports ios/AISetlog/Views/Record/CaptionStickerView.swift: a single draggable / pinch-scalable /
// rotatable caption, placed as a fraction (x, y) of the video frame, styled per CaptionSticker.
@Composable
fun BoxScope.CaptionStickerOverlay(
    caption: Caption,
    stageSize: IntSize,
    selected: Boolean,
    onSelect: () -> Unit,
    onChange: (CaptionSticker) -> Unit,
    onDelete: () -> Unit,
) {
    val text = caption.text.trim()
    if (text.isEmpty() || stageSize.width == 0 || stageSize.height == 0) return
    val sticker = caption.sticker ?: CaptionSticker()
    val style = styleFromWire(sticker.style)
    val tint = tintFromWire(sticker.tint)
    val plate = style.plate()
    val minEdge = min(stageSize.width, stageSize.height).toFloat()
    val fontSizeSp = (minEdge * (if (style == CaptionStyle.HEADLINE) 0.092f else 0.062f) * sticker.scale / 2.75f).sp

    Box(
        Modifier
            .align(Alignment.Center)
            .graphicsLayer {
                translationX = (sticker.x.toFloat() - 0.5f) * stageSize.width
                translationY = (sticker.y.toFloat() - 0.5f) * stageSize.height
                rotationZ = sticker.angle.toFloat()
            }
            .fillMaxWidth(0.76f)
            .pointerInput(sticker.x, sticker.y, sticker.scale, sticker.angle) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    val moved = sticker.reshaped(
                        x = sticker.x + pan.x / stageSize.width,
                        y = sticker.y + pan.y / stageSize.height,
                        scale = sticker.scale * zoom,
                        angle = sticker.angle + rotation,
                    )
                    val snapped = CaptionGestureMath.snapToCentre(moved.x)
                    onChange(if (snapped != null) moved.reshaped(x = snapped) else moved)
                }
            }
            .pointerInput(Unit) { detectTapGestures { onSelect() } },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = if (plate != null) {
                val base = if (plate.isWhite) Color.White else Color(0xFF111111)
                Modifier
                    .clip(RoundedCornerShape((fontSizeSp.value * (1 + plate.padV * 2) * plate.radius).dp))
                    .background(base.copy(alpha = plate.opacity))
                    .padding(
                        horizontal = (fontSizeSp.value * plate.padH).dp,
                        vertical = (fontSizeSp.value * plate.padV).dp,
                    )
            } else {
                Modifier
            },
        ) {
            Text(
                text,
                color = tint.color,
                fontSize = fontSizeSp,
                fontWeight = if (style == CaptionStyle.HEADLINE) FontWeight.Black else FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }

        if (selected) {
            Box(
                Modifier
                    .padding(8.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.92f), RoundedCornerShape(9.dp))
                    .align(Alignment.Center),
            )
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-14).dp, y = (-14).dp)
                    .size(28.dp)
                    .oneDaySoftShadow(CircleShape, strength = 0.3f)
                    .background(Color.White, CircleShape)
                    .pointerInput(Unit) { detectTapGestures { onDelete() } },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Close,
                    Strings.pick("删除字幕", "Delete caption"),
                    tint = Color(0xFF0F2E6B),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

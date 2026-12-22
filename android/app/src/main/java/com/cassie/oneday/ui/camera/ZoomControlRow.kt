package com.cassie.oneday.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.ui.theme.OneDay
import kotlin.math.abs
import kotlin.math.roundToInt

// Ports ios/AISetlog/Views/Record/ZoomControlRow.swift's preset chip track (the custom-zoom slider
// is left out of the Android pass: presets cover the task's "zoom presets" ask).
@Composable
fun ZoomControlRow(zoomRatio: Float, zoomRange: ClosedFloatingPointRange<Float>, onZoom: (Float) -> Unit) {
    val presets = remember(zoomRange) {
        listOf(0.5f, 1f, 2f, 3f).filter { it in zoomRange }.ifEmpty { listOf(1f) }
    }
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.32f))
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        presets.forEach { preset ->
            val selected = abs(preset - zoomRatio) < 0.05f
            Zoom(label = presetLabel(preset), selected = selected) { onZoom(preset) }
        }
        val isOffPreset = presets.none { abs(it - zoomRatio) < 0.05f }
        if (isOffPreset) Zoom(label = presetLabel(zoomRatio), selected = true) {}
    }
}

@Composable
private fun Zoom(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier
            .padding(horizontal = 3.dp)
            .clip(CircleShape)
            .background(if (selected) OneDay.colors.brand else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
    }
}

private fun presetLabel(zoom: Float): String {
    val rounded = (zoom * 10).roundToInt() / 10f
    val text = if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
    return "${text}x"
}

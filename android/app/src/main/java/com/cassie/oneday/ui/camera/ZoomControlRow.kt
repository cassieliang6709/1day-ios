package com.cassie.oneday.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.ui.design.oneDaySoftShadow
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.closeCustomZoom
import com.cassie.oneday.i18n.customZoom
import com.cassie.oneday.i18n.zoomSlider
import com.cassie.oneday.i18n.zoomTo
import com.cassie.oneday.media.CameraZoom
import com.cassie.oneday.ui.theme.OneDay

// Ports ios/AISetlog/Views/Record/ZoomControlRow.swift: preset chips separated by tick marks, a
// drag across the track that zooms continuously, and a slider that opens from the selected chip.
@Composable
fun ZoomControlRow(
    presets: List<Float>,
    zoom: Float,
    min: Float,
    max: Float,
    showsSlider: Boolean,
    onShowsSlider: (Boolean) -> Unit,
    onZoom: (Float) -> Unit,
) {
    if (showsSlider) {
        ZoomSliderRow(zoom, min, CameraZoom.maxDisplay(max), onClose = { onShowsSlider(false) }, onZoom = onZoom)
    } else {
        ZoomTrack(presets, zoom, onShowsSlider, onZoom)
    }
}

@Composable
private fun ZoomTrack(presets: List<Float>, zoom: Float, onShowsSlider: (Boolean) -> Unit, onZoom: (Float) -> Unit) {
    val current by rememberUpdatedState(zoom)
    val density = LocalDensity.current
    val isOffPreset = presets.none { CameraZoom.isSame(it, zoom) }
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .pointerInput(Unit) {
                var start = 0f
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { start = current; dragged = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        dragged += amount
                        onZoom(CameraZoom.zoom(with(density) { dragged.toDp().value }, start))
                    },
                )
            }
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        presets.forEachIndexed { index, preset ->
            if (index > 0) Ticks()
            val selected = CameraZoom.isSame(zoom, preset)
            ZoomChip(
                text = CameraZoom.label(preset),
                selected = selected,
                description = if (selected) Strings.customZoom else Strings.zoomTo(CameraZoom.label(preset)),
            ) { if (selected) onShowsSlider(true) else onZoom(preset) }
        }
        if (isOffPreset) {
            Ticks()
            ZoomChip(CameraZoom.label(zoom), selected = true, description = Strings.customZoom) { onShowsSlider(true) }
        }
    }
}

@Composable
private fun Ticks() {
    Row(Modifier.padding(horizontal = 5.dp), horizontalArrangement = Arrangement.spacedBy(2.5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(5) { i ->
            Box(
                Modifier
                    .width(1.5.dp)
                    .height(if (i == 2) 11.dp else 7.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (i == 2) 0.85f else 0.45f)),
            )
        }
    }
}

@Composable
private fun ZoomChip(text: String, selected: Boolean, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .height(30.dp)
            .widthIn(min = 34.dp)
            .clip(CircleShape)
            .background(if (selected) OneDay.colors.brand else Color.Black.copy(alpha = 0.28f))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = description
                this.selected = selected
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.82f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ZoomSliderRow(zoom: Float, min: Float, max: Float, onClose: () -> Unit, onZoom: (Float) -> Unit) {
    // iOS draws a round white thumb on a thin track; Material 3's default is a bar thumb on a lilac track.
    val colors = SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = OneDay.colors.brand,
        inactiveTrackColor = Color.White.copy(alpha = 0.3f),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(44.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBackIos, Strings.closeCustomZoom, tint = Color.White, modifier = Modifier.size(12.dp).padding(start = 2.dp))
            }
        }
        Slider(
            value = zoom.coerceIn(min, maxOf(min, max)),
            onValueChange = onZoom,
            valueRange = min..maxOf(min + 0.01f, max),
            colors = colors,
            thumb = {
                Box(Modifier.size(24.dp).oneDaySoftShadow(CircleShape, strength = 0.3f).background(Color.White, CircleShape))
            },
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    colors = colors,
                    thumbTrackGapSize = 0.dp,
                    drawStopIndicator = null,
                    modifier = Modifier.height(4.dp),
                )
            },
            modifier = Modifier.weight(1f).semantics { contentDescription = Strings.zoomSlider },
        )
        Text(
            CameraZoom.label(zoom),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 44.dp),
        )
    }
}

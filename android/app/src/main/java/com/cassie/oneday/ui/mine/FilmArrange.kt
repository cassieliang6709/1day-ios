package com.cassie.oneday.ui.mine

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.back
import com.cassie.oneday.i18n.libraryMakeVlogCTA
import com.cassie.oneday.i18n.vlogArrangeTitle
import com.cassie.oneday.ui.camera.LoopingClipPlayer
import com.cassie.oneday.ui.design.IconBubble
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType

private val TILE_WIDTH = 66.dp
private val TILE_HEIGHT = 104.dp

// Ports ios/AISetlog/Views/Library/LibraryVlogArrange.swift: the picked clip loops large on top,
// a strip of tiles below that can be held and dragged into a new order.
@Composable
fun FilmArrange(clips: List<LocalClip>, aspectRatio: Float, onDone: (List<LocalClip>) -> Unit) {
    var order by remember { mutableStateOf(clips) }
    var previewingId by remember { mutableStateOf(clips.firstOrNull()?.id) }
    val previewing = order.firstOrNull { it.id == previewingId } ?: order.firstOrNull()

    Column(
        Modifier.fillMaxSize().padding(top = OneDaySpace.xl, bottom = OneDaySpace.m),
        verticalArrangement = Arrangement.spacedBy(OneDaySpace.l),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(Icons.AutoMirrored.Filled.ArrowBack, Strings.back, { onDone(order) })
            Text(
                Strings.vlogArrangeTitle, style = OneDayType.headline, color = OneDay.colors.ink,
                modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.size(44.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = OneDaySpace.xl), contentAlignment = Alignment.Center) {
            if (previewing != null) {
                key(previewing.id) {
                    Box(Modifier.aspectRatio(aspectRatio).clip(RoundedCornerShape(OneDayRadius.card))) {
                        ClipThumbnail(OneDayApp.instance.library.file(previewing), Modifier.fillMaxSize())
                        LoopingClipPlayer(OneDayApp.instance.library.file(previewing))
                        ClockLabel(previewing, Modifier.align(Alignment.BottomEnd).padding(OneDaySpace.m))
                    }
                }
            }
        }

        ArrangeStrip(order, previewing?.id, onPreview = { previewingId = it }, onReorder = { order = it })

        PrimaryActionButton(
            Strings.libraryMakeVlogCTA, { onDone(order) },
            modifier = Modifier.padding(horizontal = OneDaySpace.xl),
        )
    }
}

@Composable
private fun ArrangeStrip(
    order: List<LocalClip>, previewingId: String?, onPreview: (String) -> Unit, onReorder: (List<LocalClip>) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val step = with(LocalDensity.current) { (TILE_WIDTH + OneDaySpace.s).toPx() }
    val current by rememberUpdatedState(order)
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    Row(
        Modifier.fillMaxWidth().height(112.dp).horizontalScroll(rememberScrollState())
            .padding(horizontal = OneDaySpace.xl, vertical = OneDaySpace.xs),
        horizontalArrangement = Arrangement.spacedBy(OneDaySpace.s, Alignment.CenterHorizontally),
    ) {
        order.forEach { clip ->
            key(clip.id) {
                val dragging = draggingId == clip.id
                ArrangeTile(
                    clip = clip,
                    shown = clip.id == previewingId,
                    modifier = Modifier
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationX = if (dragging) dragOffset else 0f
                            val scale = if (dragging) 1.06f else 1f
                            scaleX = scale
                            scaleY = scale
                        }
                        .clickable { onPreview(clip.id) }
                        .pointerInput(clip.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingId = clip.id
                                    dragOffset = 0f
                                },
                                onDragEnd = { draggingId = null; dragOffset = 0f },
                                onDragCancel = { draggingId = null; dragOffset = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.x
                                    val list = current
                                    val from = list.indexOfFirst { it.id == clip.id }
                                    val to = when {
                                        dragOffset > step / 2 && from < list.lastIndex -> from + 1
                                        dragOffset < -step / 2 && from > 0 -> from - 1
                                        else -> from
                                    }
                                    if (to != from) {
                                        onReorder(list.toMutableList().apply { add(to, removeAt(from)) })
                                        dragOffset -= (to - from) * step
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    }
                                },
                            )
                        },
                )
            }
        }
    }
}

@Composable
private fun ArrangeTile(clip: LocalClip, shown: Boolean, modifier: Modifier) {
    val c = OneDay.colors
    val shape = RoundedCornerShape(OneDayRadius.tile)
    Box(
        modifier.widthIn(min = TILE_WIDTH, max = TILE_WIDTH).height(TILE_HEIGHT).clip(shape)
            .semantics { contentDescription = clockTime(clip.recordedAt) },
    ) {
        ClipThumbnail(OneDayApp.instance.library.file(clip), Modifier.fillMaxSize(), beds = true)
        Box(Modifier.fillMaxSize().border(if (shown) 3.dp else 1.dp, if (shown) c.brand else c.hairline, shape))
        ClockLabel(clip, Modifier.align(Alignment.BottomEnd).padding(OneDaySpace.xs))
    }
}

@Composable
private fun ClockLabel(clip: LocalClip, modifier: Modifier) {
    Text(
        clockTime(clip.recordedAt),
        style = OneDayType.micro.copy(shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 4f)),
        color = Color.White,
        modifier = modifier,
    )
}

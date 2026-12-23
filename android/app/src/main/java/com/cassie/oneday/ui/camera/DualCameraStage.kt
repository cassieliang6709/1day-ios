package com.cassie.oneday.ui.camera

import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.cassie.oneday.media.PiPInsetLayout
import com.cassie.oneday.media.PiPRect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// Ports ios/AISetlog/Views/Record/DualCameraStage.swift: one camera fills the frame, the other
// sits in a white rounded box that can be dragged, pinched and tapped to swap.
@Composable
fun DualCameraStage(
    backPreview: Preview,
    frontPreview: Preview,
    swapped: Boolean,
    inset: PiPRect,
    editable: Boolean,
    onInsetChange: (PiPRect) -> Unit,
    onTapInset: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        var live by remember { mutableStateOf<PiPRect?>(null) }
        val shown = live ?: inset
        val latestInset by rememberUpdatedState(inset)

        // One handler for tap, drag and pinch so a small wobble while tapping doesn't move the box;
        // the stored spot is only written once the finger lifts.
        val insetModifier = Modifier
            .zIndex(1f)
            .pointerInput(editable, w, h) {
                if (!editable) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val start = latestInset
                    var scale = 1f
                    var dx = 0f
                    var dy = 0f
                    var moved = false
                    do {
                        val event = awaitPointerEvent()
                        scale *= event.calculateZoom()
                        val pan = event.calculatePan()
                        dx += pan.x
                        dy += pan.y
                        if (!moved && (abs(dx) + abs(dy) > viewConfiguration.touchSlop || abs(scale - 1f) > 0.02f)) moved = true
                        if (moved) {
                            live = PiPInsetLayout.adjusted(start, scale, dx, dy, w, h)
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    val result = live
                    if (!moved) onTapInset() else if (result != null) onInsetChange(result)
                    live = null
                }
            }

        // Both views stay in the same slots so swapping only moves them; recreating a PreviewView
        // would restart its camera stream.
        CameraSlot(backPreview, Modifier.then(if (swapped) insetFrame(shown, w, h, insetModifier) else Modifier.fillMaxSize()))
        CameraSlot(frontPreview, Modifier.then(if (swapped) Modifier.fillMaxSize() else insetFrame(shown, w, h, insetModifier)))
    }
}

@Composable
private fun insetFrame(rect: PiPRect, w: Float, h: Float, gestures: Modifier): Modifier {
    val density = LocalDensity.current
    val outer = PiPInsetLayout.box(rect, w, h)
    val border = PiPInsetLayout.border(w)
    val radius = PiPInsetLayout.cornerRadius(w)
    val innerRadius = max(radius - border, 0f)
    return with(density) {
        Modifier
            .offset { IntOffset(outer.left.roundToInt(), outer.top.roundToInt()) }
            .size(outer.width.toDp(), outer.height.toDp())
            .then(gestures)
            .shadow((border * 2).toDp(), RoundedCornerShape(radius.toDp()))
            .background(Color.White, RoundedCornerShape(radius.toDp()))
            .padding(border.toDp())
            .clip(RoundedCornerShape(innerRadius.toDp()))
    }
}

@Composable
private fun CameraSlot(preview: Preview, modifier: Modifier) {
    Box(modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    // TextureView, because a SurfaceView ignores Compose's rounded clip and z-order.
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    preview.surfaceProvider = surfaceProvider
                }
            },
        )
    }
}

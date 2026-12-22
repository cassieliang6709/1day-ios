package com.cassie.oneday.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.cassie.oneday.media.CamcorderOverlay
import com.cassie.oneday.media.CameraStyle
import com.cassie.oneday.ui.theme.OneDay
import kotlinx.coroutines.delay
import java.util.Date

// Ports ios/AISetlog/Views/Record/CameraComponents.swift's CameraShell: the rounded, bordered
// viewfinder box that frames both the live preview and the review player, with the camcorder
// overlay painted live on top (CameraStyleOverlay on iOS).
@Composable
fun CameraFrame(
    aspectRatio: Float,
    cameraStyle: CameraStyle,
    modifier: Modifier = Modifier,
    overlayTimestamp: Date? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val brand = OneDay.colors.brand
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier
            .aspectRatio(aspectRatio)
            .shadow(18.dp, shape, ambientColor = brand.copy(alpha = 0.35f))
            .clip(shape)
            .border(3.dp, brand, shape),
    ) {
        content()
        if (cameraStyle != CameraStyle.STANDARD) {
            Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { canvas ->
                    CamcorderOverlay.draw(
                        canvas.nativeCanvas,
                        size.width,
                        size.height,
                        overlayTimestamp ?: Date(now),
                    )
                }
            }
        }
    }
}

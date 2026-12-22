package com.cassie.oneday.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayPalette
import com.cassie.oneday.ui.theme.OneDayRadius

// Port of iOS Theme.swift oneDaySoftShadow / oneDayGlow and OneDaySurfaces.swift. Compose shadows
// are elevation-based, so iOS's blur radius maps to roughly half the elevation.

@Composable
fun Modifier.oneDaySoftShadow(shape: Shape, strength: Float = 1f): Modifier {
    val c = OneDay.colors
    val color = if (c.isDark) Color.Black.copy(alpha = 0.32f * strength) else OneDayPalette.identityNavy.copy(alpha = 0.18f * strength)
    return shadow((10 * strength).dp, shape, clip = false, ambientColor = color, spotColor = color)
}

@Composable
fun Modifier.oneDayGlow(shape: Shape, color: Color = OneDay.colors.brand, strength: Float = 1f): Modifier {
    val glow = color.copy(alpha = (0.55f * strength).coerceAtMost(1f))
    return shadow((10 * strength).dp, shape, clip = false, ambientColor = glow, spotColor = glow)
}

// iOS glassSurface: surface fill, hairline stroke, soft shadow. Android has no backdrop blur
// before API 31 and Compose can't sample what's behind, so this keeps the solid surface.
@Composable
fun Modifier.glassSurface(shape: Shape = RoundedCornerShape(OneDayRadius.card), tint: Color? = null): Modifier {
    val c = OneDay.colors
    return oneDaySoftShadow(shape)
        .background(c.surface, shape)
        .then(if (tint != null) Modifier.background(tint.copy(alpha = 0.10f), shape) else Modifier)
        .border(1.dp, c.hairline, shape)
}

// iOS overVideoControl: dark translucent chip with a thin white rim, for buttons drawn on video.
fun Modifier.overVideoControl(shape: Shape = CircleShape): Modifier =
    background(Color.Black.copy(alpha = 0.38f), shape).border(1.dp, Color.White.copy(alpha = 0.22f), shape)

private data class Bloom(val light: Color, val dark: Color, val size: Float, val x: Float, val y: Float, val alpha: Float, val darkAlpha: Float)

// iOS OneDayCanvas: the page colour plus four soft colour blooms. Radial gradients stand in for
// iOS's 48pt blur so it costs nothing and looks the same on every API level.
@Composable
fun OneDayCanvas(modifier: Modifier = Modifier, seed: Int = 0, content: @Composable BoxScope.() -> Unit = {}) {
    val c = OneDay.colors
    val blooms = listOf(
        Bloom(c.surfaceSoft, c.brand, 320f, -140f, -280f, 0.9f, 0.16f),
        Bloom(c.sky, c.cyan, 260f, 170f, -180f, 0.28f, 0.10f),
        Bloom(OneDayPalette.lavender, OneDayPalette.lavender, 300f, 160f, 380f, 0.16f, 0.10f),
        Bloom(OneDayPalette.mint, OneDayPalette.mint, 200f, -160f, 460f, 0.14f, 0.09f),
    )
    Box(
        modifier.fillMaxSize().background(c.canvas).drawBehind {
            blooms.forEach { b ->
                val color = (if (c.isDark) b.dark else b.light).copy(alpha = if (c.isDark) b.darkAlpha else b.alpha)
                val center = Offset(
                    size.width / 2 + (b.x + (seed % 3) * 18f).dp.toPx(),
                    size.height / 2 + (b.y - (seed % 2) * 24f).dp.toPx(),
                )
                val radius = (b.size / 2 + 48f).dp.toPx()
                drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius), radius, center)
            }
        },
        content = content,
    )
}

package com.cassie.oneday.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class AppSkin { CREAM, BLUE }

@Immutable
data class OneDayColors(
    val brand: Color,
    val brandLight: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val brandText: Color,
    val onBrand: Color,
    val canvas: Color,
    val surface: Color,
    val surfaceSoft: Color,
    val hairline: Color,
    val sky: Color,
    val cyan: Color,
    val isDark: Boolean,
) {
    val brandGradient: Brush get() = Brush.linearGradient(listOf(brand, brandLight))
    val brandHorizontal: Brush get() = Brush.horizontalGradient(listOf(brand, brandLight))
}

private fun hex(v: Long) = Color(0xFF000000 or v)

fun oneDayColors(skin: AppSkin, dark: Boolean): OneDayColors {
    val cream = skin == AppSkin.CREAM
    fun pick(creamLight: Long, creamDark: Long, blueLight: Long, blueDark: Long) =
        hex(if (cream) (if (dark) creamDark else creamLight) else (if (dark) blueDark else blueLight))
    val brand = if (cream) hex(0xFFCB45) else hex(0x1677FF)
    return OneDayColors(
        brand = brand,
        brandLight = if (cream) hex(0xFFE08A) else hex(0x4D93FF),
        ink = pick(0x3A2B1B, 0xF3E3C3, 0x0F2E6B, 0x9AB7FF),
        inkSoft = pick(0x7A6650, 0xC9B593, 0x5B7099, 0x7E95C5),
        inkFaint = pick(0x8F7C66, 0xA08D70, 0x6F84A8, 0x657FAF),
        brandText = pick(0x8A5A00, 0xFFD66B, 0x0F62D6, 0x8CB8FF),
        onBrand = if (cream) hex(0x3A2B1B) else Color.White,
        canvas = pick(0xFFF8E8, 0x1E1912, 0xF5F8FF, 0x131B2A),
        surface = pick(0xFFFFFF, 0x2A2219, 0xFFFFFF, 0x171F33),
        surfaceSoft = pick(0xFFF1CC, 0x3A2F22, 0xDCEBFF, 0x22304D),
        hairline = if (dark) Color.White.copy(alpha = 0.16f)
        else (if (cream) hex(0x3A2B1B) else hex(0x1677FF)).copy(alpha = 0.10f),
        sky = if (cream) hex(0xFFD98A) else hex(0x7FB4FF),
        cyan = if (cream) hex(0xFFB86B) else hex(0x38B6FF),
        isDark = dark,
    )
}

object OneDayPalette {
    val lavender = hex(0xB3A4FF)
    val mint = hex(0x5FD6B4)
    val identityNavy = hex(0x0F2E6B)
}

object OneDayRadius {
    val tile = 12.dp
    val chip = 14.dp
    val card = 24.dp
    val hero = 32.dp
}

object OneDaySpace {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val hit = 44.dp
    val tabBarClearance = 78.dp
}

// SF Rounded can't ship on Android (Apple font licence); system sans keeps CJK glyphs consistent.
private val Rounded = FontFamily.SansSerif

object OneDayType {
    val title = TextStyle(fontFamily = Rounded, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    val headline = TextStyle(fontFamily = Rounded, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    val body = TextStyle(fontFamily = Rounded, fontSize = 17.sp)
    val callout = TextStyle(fontFamily = Rounded, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    val subhead = TextStyle(fontFamily = Rounded, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    val caption = TextStyle(fontFamily = Rounded, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val micro = TextStyle(fontFamily = Rounded, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
}

val LocalOneDayColors = staticCompositionLocalOf { oneDayColors(AppSkin.CREAM, false) }

object OneDay {
    val colors: OneDayColors
        @Composable get() = LocalOneDayColors.current
}

// Material reads its own slots for dialogs, menus, switches and text fields. Left at defaults they
// paint a lavender container with brand-yellow buttons, which is unreadable; brandText is the
// brand colour that passes contrast on surface.
private fun materialScheme(c: OneDayColors): ColorScheme {
    val base = if (c.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.brandText,
        onPrimary = c.surface,
        background = c.canvas,
        onBackground = c.ink,
        surface = c.surface,
        onSurface = c.ink,
        onSurfaceVariant = c.inkSoft,
        surfaceContainerLowest = c.surface,
        surfaceContainerLow = c.surface,
        surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.surfaceSoft,
        outline = c.inkFaint,
        outlineVariant = c.hairline,
    )
}

@Composable
fun OneDayTheme(skin: AppSkin = AppSkin.CREAM, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = oneDayColors(skin, dark)
    val scheme = materialScheme(colors)
    CompositionLocalProvider(LocalOneDayColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

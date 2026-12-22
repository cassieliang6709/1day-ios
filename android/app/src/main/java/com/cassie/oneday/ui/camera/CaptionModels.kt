package com.cassie.oneday.ui.camera

import androidx.compose.ui.graphics.Color
import com.cassie.oneday.model.CaptionSticker
import kotlin.math.abs

// Ports ios/AISetlog/Presentation/CaptionGestureMath.swift's centre-snap (the rest of its gesture
// math — corner-drag scale/rotation — is handled by Compose's built-in detectTransformGestures).
object CaptionGestureMath {
    fun snapToCentre(fraction: Double, threshold: Double = 0.028): Double? =
        if (abs(fraction - 0.5) <= threshold) 0.5 else null
}

// Ports ios/AISetlog/Models/DayCard.swift CaptionSticker.Style/Tint and Theme.swift's tint colours.
enum class CaptionStyle { OUTLINE, BAND, SOLID, LIGHT, HEADLINE }

enum class CaptionTint(val color: Color) {
    WHITE(Color.White),
    BLACK(Color(0xFF111111)),
    BLUE(Color(0xFF1677FF)),
    CYAN(Color(0xFF38B6FF)),
    MINT(Color(0xFF4FD1A5)),
    BUTTER(Color(0xFFFFCE73)),
    CORAL(Color(0xFFFF6B4A)),
    ROSE(Color(0xFFE8407A)),
    LAVENDER(Color(0xFFB3A4FF)),
    VIOLET(Color(0xFF7B5CFF)),
    BLUSH(Color(0xFFFF9DB3)),
    INK(Color(0xFF0F2E6B)),
    ;

    val isDark: Boolean get() = this == BLACK || this == INK
}

data class StickerPlate(val isWhite: Boolean, val opacity: Float, val radius: Float, val padH: Float, val padV: Float)

fun CaptionStyle.plate(): StickerPlate? = when (this) {
    CaptionStyle.OUTLINE, CaptionStyle.HEADLINE -> null
    CaptionStyle.BAND -> StickerPlate(isWhite = false, opacity = 0.45f, radius = 0.34f, padH = 0.8f, padV = 0.42f)
    CaptionStyle.SOLID -> StickerPlate(isWhite = false, opacity = 1f, radius = 0.14f, padH = 0.62f, padV = 0.3f)
    CaptionStyle.LIGHT -> StickerPlate(isWhite = true, opacity = 0.94f, radius = 0.14f, padH = 0.62f, padV = 0.3f)
}

val CaptionStyle.wire: String get() = name.lowercase()
fun styleFromWire(raw: String): CaptionStyle =
    CaptionStyle.entries.firstOrNull { it.wire == raw } ?: CaptionStyle.OUTLINE

val CaptionTint.wire: String get() = name.lowercase()
fun tintFromWire(raw: String?): CaptionTint = CaptionTint.entries.firstOrNull { it.wire == raw } ?: CaptionTint.WHITE

// Mirrors CaptionSticker's clamped memberwise-`with` init on iOS.
fun CaptionSticker.reshaped(
    x: Double = this.x,
    y: Double = this.y,
    style: String = this.style,
    scale: Double = this.scale,
    angle: Double = this.angle,
    tint: String? = this.tint,
): CaptionSticker = CaptionSticker(
    x = x.coerceIn(0.08, 0.92),
    y = y.coerceIn(0.08, 0.92),
    style = style,
    scale = (if (scale.isFinite()) scale else 1.0).coerceIn(0.55, 2.2),
    angle = (if (angle.isFinite()) angle else 0.0).coerceIn(-35.0, 35.0),
    tint = tint,
)

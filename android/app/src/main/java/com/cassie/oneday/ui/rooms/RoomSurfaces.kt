package com.cassie.oneday.ui.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.roomHasNew
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDayType
import java.io.File

// Local copies of iOS oneDaySoftShadow / oneDayGlow / glassSurface. They belong in the shared
// design package; listed in the hand-over note so the lead can lift them.
private val ShadowNavy = Color(0xFF0F2E6B)

@Composable
fun Modifier.oneDaySoftShadow(shape: Shape, strength: Float = 1f): Modifier {
    val color = if (OneDay.colors.isDark) Color.Black.copy(alpha = 0.32f * strength)
    else ShadowNavy.copy(alpha = 0.07f * strength)
    return shadow((9 * strength).dp, shape, clip = false, ambientColor = color, spotColor = color)
}

@Composable
fun Modifier.oneDayGlow(shape: Shape, strength: Float = 1f, color: Color = OneDay.colors.brand): Modifier {
    val c = color.copy(alpha = 0.28f * strength)
    return shadow((9 * strength).dp, shape, clip = false, ambientColor = c, spotColor = c)
}

@Composable
fun Modifier.glassSurface(radius: androidx.compose.ui.unit.Dp = OneDayRadius.card): Modifier {
    val shape = RoundedCornerShape(radius)
    return oneDaySoftShadow(shape).clip(shape).background(OneDay.colors.surface)
        .border(1.dp, OneDay.colors.hairline, shape)
}

// iOS StoryCoverPlaceholder: tinted bed with a faint camera glyph, shown before any clip exists.
@Composable
fun StoryCoverPlaceholder(modifier: Modifier = Modifier) {
    Box(modifier.background(OneDay.colors.brand.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Videocam, null, Modifier.size(26.dp), tint = OneDay.colors.brandText.copy(alpha = 0.45f))
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
// iOS PortraitTile: 3:4 cover, caption scrim, accessory badge top-left, title + subtitle below.
@Composable
fun PortraitTile(
    thumb: File?,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    hasNew: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    accessory: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.oneDaySoftShadow(shape, 0.45f).clip(shape).background(OneDay.colors.surface)
            .border(1.dp, OneDay.colors.hairline, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            if (thumb != null) {
                AsyncImage(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                StoryCoverPlaceholder(Modifier.fillMaxSize())
            }
            if (!caption.isNullOrEmpty()) {
                Text(
                    caption,
                    style = OneDayType.caption.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                        .padding(start = 10.dp, end = 10.dp, top = 20.dp, bottom = 10.dp),
                )
            }
            Box(Modifier.align(Alignment.TopStart).padding(8.dp)) { accessory() }
        }
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, style = OneDayType.subhead.copy(fontWeight = FontWeight.Bold),
                    color = OneDay.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hasNew) {
                    val label = Strings.roomHasNew
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(7.dp).clip(CircleShape).background(OneDay.colors.brand)
                            .semantics { contentDescription = label },
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                subtitle, style = OneDayType.caption.copy(fontWeight = FontWeight.Medium),
                color = OneDay.colors.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

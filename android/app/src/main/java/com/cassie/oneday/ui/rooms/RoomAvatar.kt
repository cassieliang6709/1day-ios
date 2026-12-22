package com.cassie.oneday.ui.rooms

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import coil3.compose.AsyncImage
import com.cassie.oneday.R
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.defaultMemberName
import com.cassie.oneday.i18n.memberCount
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayType
import java.io.File

// iOS Identity.paletteUIColors, same order: a friend's dot must be the same colour on both phones.
private val IdentityPalette = listOf(
    Color(0xFF0F2E6B), Color(0xFF3167B6), Color(0xFF007F91), Color(0xFF18652E),
    Color(0xFFAD6102), Color(0xFFE00B4C), Color(0xFF6E12C6), Color(0xFF343F50),
)

val OneDayMint = Color(0xFF5FD6B4)

// iOS Identity.derivedIndex: sum of unicode scalars, not hashCode, so both platforms agree.
fun identityTint(name: String?): Color {
    if (name.isNullOrEmpty()) return Color(0xFFFFCB45)
    val sum = name.codePoints().toArray().sum()
    return IdentityPalette[sum % IdentityPalette.size]
}

fun identityInitial(name: String?): String {
    val first = name?.codePoints()?.findFirst() ?: return ""
    if (!first.isPresent) return ""
    return String(Character.toChars(first.asInt)).uppercase()
}

// iOS AvatarDot: photo avatar, else initial on the identity tint, else the mascot.
@Composable
fun RoomAvatar(
    name: String?,
    avatarFile: File?,
    size: Dp,
    modifier: Modifier = Modifier,
    isPending: Boolean = false,
    isYou: Boolean = false,
) {
    val tint = identityTint(name)
    val hasName = !name.isNullOrEmpty()
    val photo = avatarFile?.takeIf { it.exists() }
    val background: Brush = when {
        photo != null -> Brush.linearGradient(listOf(Color.White, Color.White))
        isPending -> Brush.linearGradient(listOf(tint.copy(alpha = 0.14f), tint.copy(alpha = 0.14f)))
        hasName -> Brush.verticalGradient(listOf(lighten(tint), tint))
        else -> Brush.linearGradient(listOf(OneDay.colors.surfaceSoft, OneDay.colors.surfaceSoft))
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size).clip(CircleShape).background(background),
            contentAlignment = Alignment.Center,
        ) {
            val dim = if (isPending) 0.58f else 1f
            when {
                photo != null -> AsyncImage(
                    photo, null, Modifier.fillMaxSize().scale(1.12f).alpha(dim), contentScale = ContentScale.Crop,
                )
                hasName -> Text(
                    identityInitial(name),
                    style = OneDayType.callout.copy(fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Bold),
                    color = if (isPending) tint else Color.White,
                )
                else -> Image(
                    painterResource(R.drawable.mascot_cream), null,
                    Modifier.fillMaxSize().alpha(dim), contentScale = ContentScale.Crop,
                )
            }
        }
        if (isPending) {
            Canvas(Modifier.size(size)) {
                val w = 1.5.dp.toPx()
                drawCircle(
                    tint.copy(alpha = 0.5f), radius = this.size.minDimension / 2 - w / 2,
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
                )
            }
        }
        Box(Modifier.size(size).border(size * 0.06f, Color.White, CircleShape))
        if (isYou) {
            Box(Modifier.requiredSize(size * 1.14f).border(size * 0.07f, OneDayMint, CircleShape))
        }
    }
}

private fun lighten(c: Color) = Color(
    red = c.red + (1f - c.red) * 0.18f, green = c.green + (1f - c.green) * 0.18f,
    blue = c.blue + (1f - c.blue) * 0.18f, alpha = c.alpha,
)

// iOS AvatarStack: overlapping row with a "+N" dot once it runs past maxShown.
@Composable
fun AvatarStack(
    names: List<String>,
    modifier: Modifier = Modifier,
    maxShown: Int = 4,
    size: Dp = 30.dp,
    you: String? = null,
    files: Map<String, File?> = emptyMap(),
) {
    val spoken = names.filter { it.isNotEmpty() }.joinToString(", ")
    Row(modifier.semantics { contentDescription = spoken }) {
        names.take(maxShown).forEachIndexed { index, name ->
            RoomAvatar(name, files[name], size, Modifier.offset(x = -(size * 0.3f) * index), isYou = name == you)
        }
        if (names.size > maxShown) {
            Box(
                Modifier.offset(x = -(size * 0.3f) * maxShown).size(size).clip(CircleShape)
                    .background(OneDay.colors.surfaceSoft).border(size * 0.06f, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "+${names.size - maxShown}",
                    style = OneDayType.caption.copy(fontSize = (size.value * 0.34f).sp, fontWeight = FontWeight.Bold),
                    color = OneDay.colors.brandText,
                )
            }
        }
    }
}

// iOS RoomAvatarLayout: a fixed 86×68 badge whose dots shrink and rearrange as the room fills up.
private const val ClusterWidth = 86f
private const val ClusterHeight = 68f

private fun clusterLayout(count: Int): Pair<Float, List<Pair<Float, Float>>> = when (count) {
    1 -> 42f to listOf(43f to 34f)
    2 -> 36f to listOf(28f to 26f, 57f to 42f)
    3 -> 32f to listOf(43f to 18f, 25f to 48f, 61f to 48f)
    4 -> 30f to listOf(26f to 18f, 60f to 18f, 26f to 50f, 60f to 50f)
    5 -> 28f to listOf(15f to 23f, 43f to 23f, 71f to 23f, 29f to 45f, 57f to 45f)
    else -> {
        val rows = (count + 2) / 3
        minOf(27f, ClusterHeight / rows * 0.88f) to (0 until count).map { i ->
            ((i % 3) + 0.5f) * ClusterWidth / 3 to ((i / 3) + 0.5f) * ClusterHeight / rows
        }
    }
}

@Composable
fun RoomAvatarCluster(
    members: List<Pair<String, String>>,
    avatarFiles: Map<String, File?>,
    modifier: Modifier = Modifier,
    you: String? = null,
) {
    val shown = members.ifEmpty { listOf("loading" to "") }
    val (diameter, centers) = clusterLayout(shown.size)
    val label = (listOf(Strings.memberCount(shown.size)) +
        shown.map { it.second.ifEmpty { Strings.defaultMemberName } }).joinToString(", ")
    Box(modifier.size(ClusterWidth.dp, ClusterHeight.dp).semantics { contentDescription = label }) {
        shown.forEachIndexed { index, (id, name) ->
            val (x, y) = centers[index]
            RoomAvatar(
                name.ifEmpty { null }, avatarFiles[id], diameter.dp,
                Modifier.offset((x - diameter / 2).dp, (y - diameter / 2).dp),
                isYou = id == you,
            )
        }
    }
}

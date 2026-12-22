package com.cassie.oneday.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.cassie.oneday.R
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.shell.Tab
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType

@Composable
private fun pressScale(source: MutableInteractionSource, pressed: Float): Float {
    val isPressed by source.collectIsPressedAsState()
    return if (isPressed) pressed else 1f
}

@Composable
fun PrimaryActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxWidth()
            .scale(pressScale(src, 0.975f))
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .background(OneDay.colors.brandGradient)
            .clickable(src, null, enabled = enabled, onClick = onClick)
            .padding(vertical = 17.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = OneDayType.headline, color = OneDay.colors.onBrand)
    }
}

@Composable
fun ToolButton(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    val src = remember { MutableInteractionSource() }
    Column(
        Modifier.scale(pressScale(src, 0.94f)).alpha(if (enabled) 1f else 0.4f)
            .clickable(src, null, enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OneDaySpace.xs),
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(OneDay.colors.surfaceSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = OneDay.colors.brandText)
        }
        Text(label, style = OneDayType.caption, color = OneDay.colors.brandText)
    }
}

@Composable
fun SoftActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(CircleShape).background(OneDay.colors.surfaceSoft).clickable(onClick = onClick)
            .padding(horizontal = OneDaySpace.xl, vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = OneDayType.callout, color = OneDay.colors.brandText) }
}

@Composable
fun CapsuleButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null,
    emphasized: Boolean = false, enabled: Boolean = true, loading: Boolean = false,
) {
    val c = OneDay.colors
    Row(
        modifier.height(38.dp).alpha(if (enabled) 1f else 0.45f).clip(CircleShape)
            .background(if (emphasized) c.brand else c.brand.copy(alpha = 0.18f))
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = OneDaySpace.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val fg = if (emphasized) c.onBrand else c.ink
        if (loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = fg)
        else if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = fg)
        Text(text, style = OneDayType.callout, color = fg)
    }
}

@Composable
fun TextActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onClick).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        Text(text, style = OneDayType.callout, color = OneDay.colors.brandText)
    }
}

@Composable
fun IconBubble(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(OneDay.colors.surfaceSoft), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, Modifier.size(18.dp), tint = OneDay.colors.ink)
        }
    }
}

@Composable
fun GoogleSignInButton(onClick: () -> Unit, height: Int = 50, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(height.dp).clip(CircleShape).background(Color.White)
            .border(BorderStroke(1.dp, Color(0x33000000)), CircleShape).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.google_g), null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(Strings.pick("通过 Google 登录", "Sign in with Google"), style = OneDayType.callout, color = Color(0xFF1F1F1F))
    }
}

@Composable
fun ClipTileFrame(modifier: Modifier = Modifier, selectedIndex: Int? = null, content: @Composable () -> Unit) {
    val c = OneDay.colors
    Box(modifier.aspectRatio(3f / 4f).clip(RoundedCornerShape(OneDayRadius.tile))) {
        content()
        if (selectedIndex != null) {
            Box(Modifier.matchParentSizeCompat().border(3.dp, c.brand, RoundedCornerShape(OneDayRadius.tile)))
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(CircleShape).background(c.brand),
                contentAlignment = Alignment.Center,
            ) { Text("${selectedIndex + 1}", style = OneDayType.caption, color = c.onBrand) }
        }
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.fillMaxWidth().aspectRatio(3f / 4f))

@Composable
fun EmptyShootTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = OneDay.colors
    Column(
        modifier.aspectRatio(3f / 4f).clip(RoundedCornerShape(OneDayRadius.tile)).background(c.brand.copy(alpha = 0.18f))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.CameraAlt, null, tint = c.brandText)
        Spacer(Modifier.height(4.dp))
        Text(Strings.pick("拍一段", "Film one"), style = OneDayType.caption, color = c.brandText)
    }
}

@Composable
fun FloatingTabBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val c = OneDay.colors
    Row(
        modifier.shadow(20.dp, CircleShape, ambientColor = c.ink.copy(alpha = 0.16f), spotColor = c.ink.copy(alpha = 0.16f))
            .clip(CircleShape).background(c.surface.copy(alpha = 0.92f))
            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TabSegment(Tab.CAMERA, Strings.pick("拍摄", "Camera"), Icons.Outlined.CameraAlt, Icons.Filled.CameraAlt, selected, onSelect)
        TabSegment(Tab.ROOMS, Strings.pick("房间", "Rooms"), Icons.Outlined.People, Icons.Filled.People, selected, onSelect)
    }
}

@Composable
private fun TabSegment(tab: Tab, label: String, icon: ImageVector, active: ImageVector, selected: Tab, onSelect: (Tab) -> Unit) {
    val c = OneDay.colors
    val on = tab == selected
    val fg by animateColorAsState(if (on) c.onBrand else c.inkSoft, label = "tab")
    Row(
        Modifier.defaultMinSize(minHeight = 44.dp).clip(CircleShape)
            .then(if (on) Modifier.background(c.brandHorizontal) else Modifier)
            .clickable { onSelect(tab) }.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(if (on) active else icon, null, Modifier.size(16.dp), tint = fg)
        Text(label, style = OneDayType.subhead, color = fg)
    }
}

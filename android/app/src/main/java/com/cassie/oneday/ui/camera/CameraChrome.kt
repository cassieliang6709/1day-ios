package com.cassie.oneday.ui.camera

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.R
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.closeCamera
import com.cassie.oneday.ui.theme.OneDay

// Ports CameraComponents.swift's CuteCameraBackdrop: canvas with a faint cyan wash across the diagonal.
@Composable
fun CameraBackdrop() {
    val canvas = OneDay.colors.canvas
    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(canvas, CameraCyan.copy(alpha = 0.12f), canvas)),
        ),
    )
}

// SwiftUI's system cyan; the backdrop wash and loading spinner use it rather than the brand colour.
val CameraCyan = Color(0xFF32ADE6)

// Ports CameraGlass (circle): a 38 pt dark translucent disc with a hairline white rim inside a 44 pt
// hit target. Android has no backdrop material, so the 32 % black fill carries the contrast alone.
@Composable
fun CameraGlassButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.White,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.32f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .then(if (selected) Modifier.border(2.dp, OneDay.colors.brand, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(19.dp))
        }
    }
}

// Ports CameraGlass(.capsule) used by the "no sound" chip.
@Composable
fun CameraGlassCapsule(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.32f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) { content() }
}

// Ports RecordClipView+Lifecycle.swift's topBar: close on the left, the 1Day lockup with the slot
// title under it in the middle, and an empty 44 pt balance on the right.
@Composable
fun CameraTopBar(title: String, closeEnabled: Boolean, onClose: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onClose != null) {
            CameraGlassButton(Icons.Filled.Close, Strings.closeCamera, enabled = closeEnabled, onClick = onClose)
        } else {
            Spacer(Modifier.width(44.dp))
        }
        Spacer(Modifier.weight(1f).widthIn(min = 8.dp))
        Column(Modifier.widthIn(max = 170.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Image(
                painterResource(R.drawable.one_day_brand_lockup_cream),
                "1Day",
                Modifier.width(92.dp).height((92 * 0.49).dp),
            )
            Text(
                title,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = OneDay.colors.inkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.weight(1f).widthIn(min = 8.dp))
        Spacer(Modifier.width(44.dp))
    }
}

// Ports RecordClipView's toast: a dark capsule 130 pt above the bottom that fades after 1.9 s.
@Composable
fun BoxScope.CameraToast(text: String?) {
    var last by remember { mutableStateOf("") }
    if (text != null) last = text
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 130.dp),
    ) {
        Text(
            last,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 18.dp, vertical = 12.dp),
        )
    }
}

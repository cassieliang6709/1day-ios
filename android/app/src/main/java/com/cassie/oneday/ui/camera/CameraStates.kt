package com.cassie.oneday.ui.camera

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.cameraDeniedTitle
import com.cassie.oneday.i18n.cameraUnavailable
import com.cassie.oneday.i18n.openSettings
import com.cassie.oneday.i18n.retryCamera
import com.cassie.oneday.ui.theme.OneDay

// Ports RecordClipView+Review.swift's loadingView: top bar and a large cyan spinner.
@Composable
fun CameraLoadingView(title: String, onClose: (() -> Unit)?) {
    Column(
        Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        CameraTopBar(title, closeEnabled = true, onClose = onClose)
        Spacer(Modifier.weight(1f))
        CircularProgressIndicator(color = CameraCyan, modifier = Modifier.size(36.dp))
        Spacer(Modifier.weight(1f))
    }
}

// Ports RecordClipView+Review.swift's unavailableView: a crossed-out camera, then either "open
// Settings" (access denied) or "try again" (camera failed to start).
@Composable
fun CameraUnavailableView(title: String, denied: Boolean, onClose: (() -> Unit)?, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        CameraTopBar(title, closeEnabled = true, onClose = onClose)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Filled.VideocamOff, null, tint = OneDay.colors.inkSoft, modifier = Modifier.size(34.dp))
        Text(
            if (denied) Strings.cameraDeniedTitle else Strings.cameraUnavailable,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = OneDay.colors.ink,
        )
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(containerColor = OneDay.colors.brand, contentColor = OneDay.colors.onBrand),
        ) {
            Text(if (denied) Strings.openSettings else Strings.retryCamera, fontSize = 17.sp)
        }
        Spacer(Modifier.weight(1f))
    }
}

package com.cassie.oneday.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.ui.design.OneDayCanvas
import com.cassie.oneday.R
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.firstRunHaveAccount
import com.cassie.oneday.i18n.firstRunHeadline
import com.cassie.oneday.i18n.firstRunSoloFirst
import com.cassie.oneday.i18n.firstRunStart
import com.cassie.oneday.i18n.ok
import com.cassie.oneday.i18n.permissionCamera
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.theme.OneDay

// iOS FirstRunOnboardingView body: lockup, one headline, and the actions pinned low.
@Composable
fun FirstRunWelcome(signedIn: Boolean, onStart: () -> Unit, onSolo: () -> Unit, onHaveAccount: () -> Unit) {
    OneDayCanvas(seed = 1) {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val compact = maxHeight < 700.dp
            val inset = (maxWidth * 0.08f).coerceIn(24.dp, 36.dp)
            val topGap: Dp = (maxHeight * 0.04f).coerceAtLeast(18.dp)
            Column(Modifier.fillMaxSize().padding(horizontal = inset), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.heightIn(min = topGap).weight(1f))
                Image(
                    painterResource(R.drawable.one_day_brand_lockup_cream), "1Day",
                    Modifier.width(196.dp).height(196.dp * 0.49f),
                )
                Text(
                    Strings.firstRunHeadline, color = OneDay.colors.ink, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center, maxLines = 2, lineHeight = 36.sp,
                    modifier = Modifier.padding(top = if (compact) 20.dp else 26.dp),
                )
                Spacer(Modifier.heightIn(min = if (compact) 26.dp else 38.dp).weight(1f))
                if (signedIn) {
                    PrimaryActionButton(Strings.firstRunStart, onStart, Modifier.fillMaxWidth())
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryActionButton(Strings.firstRunSoloFirst, onSolo, Modifier.fillMaxWidth())
                        Box(
                            Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onHaveAccount).padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(Strings.firstRunHaveAccount, color = OneDay.colors.inkSoft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

// iOS PermissionPrimerView. Android has no notifications yet, so only the camera row shows; the
// microphone is asked with it because Android clips record sound.
@Composable
fun PermissionPrimer(onDone: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onDone() }
    OneDayCanvas(seed = 3) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                PermissionRow(Icons.Filled.PhotoCamera, Strings.permissionCamera)
            }
            Spacer(Modifier.weight(1f))
            PrimaryActionButton(
                Strings.ok,
                onClick = {
                    asking = true
                    launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                },
                modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = 32.dp),
                enabled = !asking,
            )
        }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(30.dp), tint = OneDay.colors.brandText)
        }
        Text(text, color = OneDay.colors.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    }
}

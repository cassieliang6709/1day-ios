package com.cassie.oneday.ui.onboarding

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cassie.oneday.ui.design.OneDayCanvas
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.R
import com.cassie.oneday.data.avatar.AvatarMaker
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.avatarAccessibility
import com.cassie.oneday.i18n.avatarConfirm
import com.cassie.oneday.i18n.avatarConfirmHeadline
import com.cassie.oneday.i18n.avatarFailed
import com.cassie.oneday.i18n.avatarGeneratingHeadline
import com.cassie.oneday.i18n.avatarNewPhoto
import com.cassie.oneday.i18n.avatarOrBuddy
import com.cassie.oneday.i18n.avatarPickPhoto
import com.cassie.oneday.i18n.avatarSkip
import com.cassie.oneday.i18n.avatarUploadHeadline
import com.cassie.oneday.i18n.avatarUseBuddy
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.design.oneDaySoftShadow
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.outlined.PhotoCamera
import com.cassie.oneday.i18n.avatarTakePhoto
import com.cassie.oneday.ui.design.SharedFiles

private val AvatarCardColor = Color(0xFFFDF3D8)
private val Ember = Color(0xFFC34B18)

private enum class AvatarStep { UPLOAD, GENERATING, CONFIRM }

// iOS AvatarSetupFlow, trimmed to what Android has: camera, photo picker and the one bundled buddy.
// Memoji and Genmoji are iOS-only.
@Composable
fun AvatarSetup(onFinish: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(AvatarStep.UPLOAD) }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var result by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun accept(png: ByteArray) {
        scope.launch {
            withContext(Dispatchers.IO) { OneDayApp.instance.avatar.save(png) }
            runCatching { RoomRepository.publishAvatar() }
            onFinish()
        }
    }
    fun generate(uri: Uri) {
        photo = uri
        error = null
        step = AvatarStep.GENERATING
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { AvatarMaker.fromUri(context, uri) } }
                .onSuccess { result = it; step = AvatarStep.CONFIRM }
                .onFailure { error = Strings.avatarFailed; step = AvatarStep.UPLOAD }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(::generate) }
    fun pick() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    // A new file per shot, so the generating card never shows Coil's cached copy of the last one.
    var shot by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) shot?.let(::generate)
    }
    // iOS takePhoto: no camera on the device falls back to the photo picker.
    fun shoot() {
        val uri = SharedFiles.uri(context, SharedFiles.cacheFile(context, "avatar", "photo-${System.currentTimeMillis()}.jpg"))
        shot = uri
        runCatching { camera.launch(uri) }.onFailure { pick() }
    }
    // The app declares CAMERA, so the system camera refuses to start until it is granted.
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) shoot()
    }
    fun takePhoto() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) shoot() else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    OneDayCanvas(seed = 3) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.heightIn(min = 24.dp).weight(1f))
            when (step) {
                AvatarStep.UPLOAD -> UploadStep(error, onTake = ::takePhoto, onPick = ::pick, onBuddy = { scope.launch { accept(buddyPng(context)) } }, onSkip = onFinish)
                AvatarStep.GENERATING -> GeneratingStep(photo)
                AvatarStep.CONFIRM -> ConfirmStep(
                    result, onAccept = { result?.let(::accept) }, onNewPhoto = { result = null; step = AvatarStep.UPLOAD },
                )
            }
        }
    }
}

@Composable
private fun Headline(text: String, modifier: Modifier = Modifier) {
    Text(text, color = OneDay.colors.ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = modifier)
}

@Composable
private fun QuietButton(text: String, onClick: () -> Unit) {
    Box(Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(text, color = OneDay.colors.inkSoft, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ColumnScope.UploadStep(error: String?, onTake: () -> Unit, onPick: () -> Unit, onBuddy: () -> Unit, onSkip: () -> Unit) {
    Headline(Strings.avatarUploadHeadline, Modifier.padding(top = 10.dp))
    PlaceholderCard(Modifier.padding(top = 40.dp).size(240.dp))
    error?.let {
        Text(it, color = Ember, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 18.dp))
    }
    Spacer(Modifier.heightIn(min = 24.dp).weight(1f))
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SourceTile(Strings.avatarTakePhoto, Icons.Outlined.PhotoCamera, onTake, Modifier.weight(1f))
            SourceTile(Strings.avatarPickPhoto, Icons.Outlined.PhotoLibrary, onPick, Modifier.weight(1f))
        }
        Text(
            Strings.avatarOrBuddy, color = OneDay.colors.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 10.dp),
        )
        Image(
            painterResource(R.drawable.mascot_cream), Strings.avatarUseBuddy,
            Modifier.size(56.dp).clip(CircleShape).background(AvatarCardColor).clickable(onClick = onBuddy).padding(4.dp),
        )
        QuietButton(Strings.avatarSkip, onSkip)
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun ColumnScope.GeneratingStep(photo: Uri?) {
    Headline(Strings.avatarGeneratingHeadline)
    AvatarCard(Modifier.padding(top = 36.dp).size(290.dp)) {
        AsyncImage(
            model = photo, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().padding(36.dp).clip(CircleShape).alpha(0.85f),
        )
    }
    Spacer(Modifier.heightIn(min = 24.dp).weight(1f))
}

@Composable
private fun ColumnScope.ConfirmStep(result: ByteArray?, onAccept: () -> Unit, onNewPhoto: () -> Unit) {
    Headline(Strings.avatarConfirmHeadline)
    val image = remember(result) { result?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    image?.let {
        Image(it, Strings.avatarAccessibility, Modifier.padding(top = 28.dp).sizeIn(maxWidth = 340.dp, maxHeight = 340.dp))
    }
    Spacer(Modifier.heightIn(min = 24.dp).weight(1f))
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryActionButton(Strings.avatarConfirm, onAccept, Modifier.fillMaxWidth())
        QuietButton(Strings.avatarNewPhoto, onNewPhoto)
    }
    Spacer(Modifier.height(18.dp))
}

// iOS AvatarPlaceholderCard: a cream disc with a dashed rim and a faint smiley.
@Composable
private fun PlaceholderCard(modifier: Modifier) {
    val rim = OneDay.colors.inkFaint
    Box(
        modifier.clip(CircleShape).background(AvatarCardColor).drawBehind {
            val stroke = 3.dp.toPx()
            drawCircle(
                rim, radius = size.minDimension / 2 - stroke / 2, center = Offset(size.width / 2, size.height / 2),
                style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 8.dp.toPx()))),
            )
        },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Outlined.SentimentSatisfied, null, Modifier.size(84.dp), tint = rim) }
}

@Composable
private fun AvatarCard(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(36.dp)
    Box(
        modifier.oneDaySoftShadow(shape, 0.6f).clip(shape).background(AvatarCardColor).padding(14.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun SourceTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(OneDayRadius.chip)
    Column(
        modifier.defaultMinSize(minHeight = 76.dp).clip(shape).background(OneDay.colors.brand.copy(alpha = 0.12f))
            .clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = OneDay.colors.brandText)
        Text(title, color = OneDay.colors.ink, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

private suspend fun buddyPng(context: Context): ByteArray = withContext(Dispatchers.IO) {
    val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.mascot_cream)
    ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}

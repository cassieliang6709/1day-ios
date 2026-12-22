package com.cassie.oneday.ui.avatar

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.avatar.AvatarMaker
import com.cassie.oneday.data.rooms.RoomRepository
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.avatarAccessibility
import com.cassie.oneday.i18n.avatarFailed
import com.cassie.oneday.ui.theme.OneDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MyAvatarImage(size: Dp, modifier: Modifier = Modifier, placeholder: @Composable () -> Unit) {
    val store = OneDayApp.instance.avatar
    val version by store.version.collectAsState()
    Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        if (version == null) {
            placeholder()
        } else {
            AsyncImage(store.file, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

// Tapping opens the system photo picker; the result becomes the avatar and goes out to every room.
@Composable
fun MyAvatarPicker(size: Dp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        working = true
        scope.launch {
            val made = withContext(Dispatchers.IO) { runCatching { AvatarMaker.fromUri(context, uri) } }
            made.onSuccess { png ->
                withContext(Dispatchers.IO) { OneDayApp.instance.avatar.save(png) }
                runCatching { RoomRepository.publishAvatar() }
            }.onFailure {
                Toast.makeText(context, Strings.avatarFailed, Toast.LENGTH_SHORT).show()
            }
            working = false
        }
    }
    val label = Strings.avatarAccessibility
    Box(
        Modifier.size(size).semantics { contentDescription = label }
            .clickable(enabled = !working, role = Role.Button) {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        contentAlignment = Alignment.Center,
    ) {
        MyAvatarImage(size) {
            Box(Modifier.fillMaxSize().background(OneDay.colors.surfaceSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Person, null, Modifier.size(size / 2), tint = OneDay.colors.brandText)
            }
        }
        if (working) CircularProgressIndicator(Modifier.size(size / 2), color = OneDay.colors.brand, strokeWidth = 2.dp)
    }
}

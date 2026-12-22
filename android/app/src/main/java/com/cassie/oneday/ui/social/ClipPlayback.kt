package com.cassie.oneday.ui.social

import com.cassie.oneday.i18n.Strings
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.model.ClipBody
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// 共享给 ChatScreen 和 PersonScreen：下载房间片段到本地 cache 再播放/截帧，
// 因为 media 下载接口要带 Bearer token，ExoPlayer 直接播远程地址拿不到鉴权。
suspend fun downloadClip(subdir: String, clip: ClipBody): File = withContext(Dispatchers.IO) {
    val dir = File(OneDayApp.instance.cacheDir, subdir).apply { mkdirs() }
    val file = File(dir, "${clip.id}.mp4")
    if (!file.exists()) OneDayApp.instance.api.download(clip.videoKey, file)
    file
}

@Composable
fun ClipThumbnail(file: File?, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(initialValue = null, file) {
        value = file?.let { f ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(f.absolutePath)
                        retriever.frameAtTime
                    } finally {
                        retriever.release()
                    }
                }.getOrNull()
            }
        }
    }
    Box(modifier.background(Color.Black)) {
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
    }
}

@Composable
fun FullscreenClipPlayer(file: File, onClose: () -> Unit) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(file.toURI().toString()))
            repeatMode = Player.REPEAT_MODE_ALL
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = {
                PlayerView(context).apply {
                    useController = false
                    this.player = player
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).size(44.dp).clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
        ) {
            Icon(Icons.Filled.Close, contentDescription = Strings.pick("关闭", "Close"), tint = Color.White)
        }
    }
}

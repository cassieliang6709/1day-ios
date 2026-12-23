package com.cassie.oneday.ui.social

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.exoplayer.ExoPlayer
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

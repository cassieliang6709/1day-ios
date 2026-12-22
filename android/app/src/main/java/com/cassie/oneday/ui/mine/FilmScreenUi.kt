package com.cassie.oneday.ui.mine

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import com.cassie.oneday.film.FilmMaker
import com.cassie.oneday.film.FilmSelectionHolder
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.IconBubble
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.design.ToolButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun FilmScreen(nav: NavController) {
    val clips = remember { FilmSelectionHolder.clips }
    val title = remember { FilmSelectionHolder.title ?: Strings.pick("我的 vlog", "My vlog") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var includeCaptions by remember { mutableStateOf(true) }
    var includeMusic by remember { mutableStateOf(true) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var isSaved by remember { mutableStateOf(false) }
    var showAdjust by remember { mutableStateOf(false) }
    var showReorder by remember { mutableStateOf(false) }
    var orderedIds by remember { mutableStateOf(clips.map { it.id }) }

    androidx.compose.runtime.LaunchedEffect(orderedIds, includeCaptions, includeMusic) {
        outputFile = null
        error = null
        isSaved = false
        val ordered = orderedIds.mapNotNull { id -> clips.firstOrNull { it.id == id } }
        runCatching { FilmMaker.build(ordered, includeCaptions, includeMusic) }
            .onSuccess { outputFile = it }
            .onFailure { error = it.message ?: Strings.pick("没做出来", "Couldn't make the film") }
    }

    Column(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl, vertical = OneDaySpace.m),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OneDaySpace.m),
        ) {
            IconBubble(Icons.AutoMirrored.Filled.ArrowBack, Strings.pick("返回", "Back"), { nav.popBackStack() })
            Text(title, style = OneDayType.title, color = OneDay.colors.ink, maxLines = 1)
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val readyFile = outputFile
            when {
                readyFile != null -> FilmPlayer(readyFile)
                error != null -> Text(error.orEmpty(), style = OneDayType.body, color = OneDay.colors.inkSoft)
                else -> CircularProgressIndicator(color = OneDay.colors.brand)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl).padding(bottom = OneDaySpace.s),
            horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xxl, Alignment.CenterHorizontally),
        ) {
            ToolButton(Icons.Filled.Reorder, Strings.pick("换顺序", "Reorder"), { showReorder = true })
            ToolButton(Icons.Filled.Tune, Strings.pick("调整", "Adjust"), { showAdjust = true })
            ToolButton(Icons.Filled.Share, Strings.pick("分享", "Share"), {
                outputFile?.let { shareFilm(context, it) }
            }, enabled = outputFile != null)
        }

        PrimaryActionButton(
            text = if (isSaved) Strings.pick("已保存", "Saved") else if (isSaving) Strings.pick("保存中…", "Saving…") else Strings.pick("保存", "Save"),
            onClick = {
                val file = outputFile ?: return@PrimaryActionButton
                scope.launch {
                    isSaving = true
                    isSaved = runCatching { saveToGallery(context, file) }.isSuccess
                    isSaving = false
                }
            },
            modifier = Modifier.padding(horizontal = OneDaySpace.xl).padding(bottom = OneDaySpace.xxl),
            enabled = outputFile != null && !isSaving && !isSaved,
        )
    }

    if (showAdjust) {
        FilmAdjustDialog(
            includeCaptions, includeMusic,
            onDismiss = { showAdjust = false },
            onApply = { captions, music -> includeCaptions = captions; includeMusic = music; showAdjust = false },
        )
    }
    if (showReorder) {
        FilmReorderDialog(
            clips = orderedIds.mapNotNull { id -> clips.firstOrNull { it.id == id } },
            onDismiss = { showReorder = false },
            onApply = { newOrder -> orderedIds = newOrder.map { it.id }; showReorder = false },
        )
    }
}

@Composable
private fun FilmPlayer(file: File) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
            playWhenReady = true
            repeatMode = ExoPlayer.REPEAT_MODE_ONE
        }
    }
    DisposableEffect(file) { onDispose { player.release() } }
    AndroidView(
        factory = { PlayerView(it).apply { this.player = player; useController = true } },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun saveToGallery(context: android.content.Context, file: File): Uri? {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "1Day_${System.currentTimeMillis()}.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/1Day")
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { input -> input.copyTo(out) } }
    values.clear()
    values.put(MediaStore.Video.Media.IS_PENDING, 0)
    resolver.update(uri, values, null, null)
    return uri
}

private fun shareFilm(context: android.content.Context, file: File) {
    val uri = runCatching {
        FileProvider.getUriForFile(context, "com.cassie.oneday.film.fileprovider", file)
    }.getOrNull() ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, Strings.pick("分享", "Share")))
}

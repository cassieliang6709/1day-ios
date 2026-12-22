package com.cassie.oneday.ui.mine

import android.content.ContentValues
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.cassie.oneday.i18n.close
import com.cassie.oneday.i18n.saveAction
import com.cassie.oneday.i18n.saveFailed
import com.cassie.oneday.i18n.savedToPhotos
import com.cassie.oneday.i18n.shareAction
import com.cassie.oneday.i18n.toolAdjust
import com.cassie.oneday.i18n.libraryNothingHere
import com.cassie.oneday.i18n.vlogFailed
import com.cassie.oneday.i18n.vlogMaking
import com.cassie.oneday.i18n.vlogReorderAction
import com.cassie.oneday.i18n.vlogRetry
import com.cassie.oneday.i18n.vlogTitle
import com.cassie.oneday.media.CameraStyleBaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cassie.oneday.ui.design.SharedFiles
import androidx.navigation.NavController
import com.cassie.oneday.film.FilmMaker
import com.cassie.oneday.film.FilmSelectionHolder
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.OneDayCanvas
import com.cassie.oneday.ui.design.IconBubble
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.design.ToolButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import java.io.File
import kotlinx.coroutines.launch

// Ports ios/AISetlog/Views/Library/LibraryVlogSheet.swift's film stage: close on the right, the
// title, the film card (or making / failed states), then Reorder · Adjust · Share and Save.
@Composable
fun FilmScreen(nav: NavController) {
    val clips = remember { FilmSelectionHolder.clips }
    val title = remember { FilmSelectionHolder.title ?: Strings.vlogTitle }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = OneDay.colors

    var includeCaptions by remember { mutableStateOf(true) }
    var includeMusic by remember { mutableStateOf(false) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var showAdjust by remember { mutableStateOf(false) }
    var showReorder by remember { mutableStateOf(false) }
    var orderedIds by remember { mutableStateOf(clips.map { it.id }) }
    var aspect by remember { mutableFloatStateOf(3f / 4f) }

    LaunchedEffect(orderedIds, includeCaptions, includeMusic, attempt) {
        outputFile = null
        failed = false
        saveMessage = null
        val ordered = orderedIds.mapNotNull { id -> clips.firstOrNull { it.id == id } }
        if (ordered.isEmpty()) return@LaunchedEffect
        runCatching { FilmMaker.build(ordered, includeCaptions, includeMusic) }
            .onSuccess { file ->
                aspect = withContext(Dispatchers.IO) { videoAspect(file) } ?: aspect
                outputFile = file
            }
            .onFailure { failed = true }
    }

    OneDayCanvas { Column(
        Modifier.fillMaxSize().padding(OneDaySpace.xl),
        verticalArrangement = Arrangement.spacedBy(OneDaySpace.l),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            IconBubble(Icons.Filled.Close, Strings.close, { nav.popBackStack() })
        }
        Text(title, style = OneDayType.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val readyFile = outputFile
            when {
                readyFile != null -> VlogPlayer(readyFile, aspect)
                clips.isEmpty() -> Text(Strings.libraryNothingHere, style = OneDayType.subhead, color = c.inkSoft)
                failed -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OneDaySpace.m)) {
                    Text(Strings.vlogFailed, style = OneDayType.subhead, color = c.inkSoft)
                    PrimaryActionButton(Strings.vlogRetry, { attempt += 1 })
                }
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OneDaySpace.m)) {
                    CircularProgressIndicator(color = c.inkSoft)
                    Text(Strings.vlogMaking, style = OneDayType.subhead, color = c.inkSoft)
                }
            }
        }

        val readyFile = outputFile
        if (readyFile != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xxl, Alignment.CenterHorizontally),
            ) {
                if (orderedIds.size > 1) {
                    ToolButton(Icons.Filled.SwapHoriz, Strings.vlogReorderAction, { showReorder = true })
                }
                ToolButton(Icons.Filled.Tune, Strings.toolAdjust, { showAdjust = true })
                ToolButton(Icons.AutoMirrored.Filled.Send, Strings.shareAction, { shareFilm(context, readyFile) })
            }

            PrimaryActionButton(
                text = Strings.saveAction,
                onClick = {
                    scope.launch {
                        isSaving = true
                        val saved = withContext(Dispatchers.IO) { runCatching { saveToGallery(context, readyFile) }.getOrNull() }
                        saveMessage = if (saved != null) Strings.savedToPhotos else Strings.saveFailed
                        isSaving = false
                    }
                },
                enabled = !isSaving,
            )
            saveMessage?.let {
                Text(it, style = OneDayType.caption, color = c.inkSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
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

private fun videoAspect(file: File): Float? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
        val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
        val r = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val (uw, uh) = CameraStyleBaker.uprightSize(w, h, r)
        if (uh > 0) uw.toFloat() / uh else null
    } catch (e: RuntimeException) {
        null
    } finally {
        retriever.release()
    }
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
        SharedFiles.uri(context, file)
    }.getOrNull() ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, Strings.pick("分享", "Share")))
}

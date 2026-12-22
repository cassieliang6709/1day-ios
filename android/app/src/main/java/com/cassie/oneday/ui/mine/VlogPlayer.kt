package com.cassie.oneday.ui.mine

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.pause
import com.cassie.oneday.i18n.play
import com.cassie.oneday.i18n.playbackPosition
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.delay
import java.io.File

// Ports ios/AISetlog/Views/Components/VlogPlayer.swift: a rounded card that plays the film once,
// tap to show or hide the control capsule (play/pause, scrubber, time), and a big play button
// whenever it's paused. The fullscreen button isn't ported.
@Composable
fun VlogPlayer(file: File, aspectRatio: Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
            playWhenReady = true
        }
    }
    var isPlaying by remember { mutableStateOf(true) }
    var current by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var showsChrome by remember { mutableStateOf(true) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    player.playWhenReady = false
                    isPlaying = false
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player) {
        while (true) {
            current = player.currentPosition
            duration = player.duration.coerceAtLeast(0L)
            delay(50)
        }
    }

    fun toggle() {
        if (player.isPlaying || player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            player.pause()
            isPlaying = false
        } else {
            if (player.playbackState == Player.STATE_ENDED || duration > 0 && current >= duration - 50) player.seekTo(0)
            player.play()
            isPlaying = true
        }
    }

    val shape = RoundedCornerShape(OneDayRadius.card)
    Box(
        modifier
            .aspectRatio(aspectRatio)
            .shadow(14.dp, shape, ambientColor = OneDay.colors.ink.copy(alpha = 0.2f), spotColor = OneDay.colors.ink.copy(alpha = 0.2f))
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .pointerInput(Unit) { detectTapGestures { showsChrome = !showsChrome } },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { PlayerView(it).apply { useController = false; this.player = player } },
        )
        AnimatedVisibility(
            visible = showsChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp),
        ) {
            Controls(isPlaying, current, duration, onToggle = ::toggle, onSeek = { player.seekTo(it) })
        }
        if (!isPlaying) {
            Box(
                Modifier.align(Alignment.Center).size(62.dp).shadow(10.dp, CircleShape).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.78f)).border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                    .clickable(onClickLabel = Strings.play) { toggle() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, Strings.play, tint = OneDay.colors.brandText, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun Controls(isPlaying: Boolean, current: Long, duration: Long, onToggle: () -> Unit, onSeek: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (isPlaying) Strings.pause else Strings.play,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
        Scrubber(current, duration, onSeek, Modifier.weight(1f))
        Text("${timecode(current)} / ${timecode(duration)}", style = OneDayType.micro, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
    }
}

@Composable
private fun Scrubber(current: Long, duration: Long, onSeek: (Long) -> Unit, modifier: Modifier) {
    var width by remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    val progress = dragging ?: if (duration > 0) (current.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Box(
        modifier.height(22.dp).onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
            .semantics { contentDescription = Strings.playbackPosition }
            .pointerInput(duration) {
                detectTapGestures { offset -> if (duration > 0) onSeek((offset.x / width * duration).toLong()) }
            }
            .pointerInput(duration) {
                detectHorizontalDragGestures(
                    onDragStart = { offset -> dragging = (offset.x / width).coerceIn(0f, 1f) },
                    onHorizontalDrag = { change, _ -> dragging = (change.position.x / width).coerceIn(0f, 1f) },
                    onDragEnd = {
                        dragging?.let { if (duration > 0) onSeek((it * duration).toLong()) }
                        dragging = null
                    },
                    onDragCancel = { dragging = null },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val barHeight = if (dragging != null) 7.dp else 4.dp
        Box(Modifier.fillMaxWidth().height(barHeight).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
        Box(Modifier.fillMaxWidth(progress.coerceAtLeast(0.01f)).height(barHeight).clip(CircleShape).background(Color.White))
    }
}

private fun timecode(ms: Long): String {
    val total = ((ms + 500) / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

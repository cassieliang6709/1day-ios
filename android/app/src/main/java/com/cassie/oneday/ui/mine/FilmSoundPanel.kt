package com.cassie.oneday.ui.mine

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.film.FilmSoundtrack
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.soundFailed
import com.cassie.oneday.i18n.soundMix
import com.cassie.oneday.i18n.soundMusic
import com.cassie.oneday.i18n.soundNextTrack
import com.cassie.oneday.i18n.soundOriginal
import com.cassie.oneday.i18n.soundTitle
import com.cassie.oneday.i18n.soundTrackName
import com.cassie.oneday.model.Mood
import com.cassie.oneday.ui.design.glassSurface
import com.cassie.oneday.ui.design.oneDaySoftShadow
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

// Ports ios/AISetlog/Views/Film/FilmSoundtrackPanel.swift: original / music / mix, and a shuffle
// to the next track that suits the day's mood. Every change remixes the finished film's audio.
// iOS's voiceover recorder is not ported yet, so its button is left out rather than shown dead.
@Composable
fun FilmSoundPanel(film: File, mood: Mood?, onMixed: (File?) -> Unit, modifier: Modifier = Modifier) {
    val c = OneDay.colors
    var mode by remember { mutableStateOf(FilmSoundtrack.Mode.MIX) }
    var track by remember { mutableStateOf(FilmSoundtrack.pick(mood)) }
    var working by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val reportMixed by rememberUpdatedState(onMixed)

    LaunchedEffect(film, mode, track) {
        working = true
        failed = false
        try {
            val out = FilmSoundtrack.render(OneDayApp.instance, film, mode, track)
            reportMixed(out.takeIf { it != film })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
            reportMixed(null)
        } finally {
            working = false
        }
    }

    Column(
        modifier.fillMaxWidth().glassSurface(RoundedCornerShape(OneDayRadius.card)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Strings.soundTitle, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = c.ink)
            Spacer(Modifier.weight(1f))
            if (working) CircularProgressIndicator(Modifier.size(16.dp), color = c.inkSoft, strokeWidth = 2.dp)
        }
        SoundModePicker(mode) { mode = it }
        if (mode != FilmSoundtrack.Mode.ORIGINAL) {
            Row(
                Modifier.height(44.dp).clickable(role = Role.Button) { track = FilmSoundtrack.pick(mood, excluding = track) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Shuffle, null, tint = c.brandText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "${Strings.soundTrackName(track.id)} · ${Strings.soundNextTrack}",
                    fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = c.brandText,
                )
            }
        }
        if (failed) Text(Strings.soundFailed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.inkSoft)
    }
}

// iOS's segmented Picker: a recessed track with the chosen segment lifted onto a white pill.
@Composable
private fun SoundModePicker(mode: FilmSoundtrack.Mode, onPick: (FilmSoundtrack.Mode) -> Unit) {
    val c = OneDay.colors
    val labels = listOf(
        FilmSoundtrack.Mode.ORIGINAL to Strings.soundOriginal,
        FilmSoundtrack.Mode.MUSIC to Strings.soundMusic,
        FilmSoundtrack.Mode.MIX to Strings.soundMix,
    )
    val track = RoundedCornerShape(9.dp)
    val pill = RoundedCornerShape(7.dp)
    Row(Modifier.fillMaxWidth().height(32.dp).background(c.ink.copy(alpha = 0.08f), track).padding(2.dp)) {
        labels.forEach { (value, label) ->
            val selected = value == mode
            val fill by animateColorAsState(if (selected) c.surface else Color.Transparent, label = "segment")
            Box(
                Modifier.weight(1f).height(28.dp)
                    .then(if (selected) Modifier.oneDaySoftShadow(pill, 0.25f) else Modifier)
                    .background(fill, pill)
                    .clickable(role = Role.Tab) { onPick(value) }
                    .semantics { this.selected = selected },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = c.ink)
            }
        }
    }
}

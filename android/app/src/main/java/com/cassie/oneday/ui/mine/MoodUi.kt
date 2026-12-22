package com.cassie.oneday.ui.mine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cassie.oneday.R
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.moodAngry
import com.cassie.oneday.i18n.moodCalm
import com.cassie.oneday.i18n.moodDone
import com.cassie.oneday.i18n.moodHappy
import com.cassie.oneday.i18n.moodPrompt
import com.cassie.oneday.i18n.moodSad
import com.cassie.oneday.i18n.moodSectionTitle
import com.cassie.oneday.i18n.moodTired
import com.cassie.oneday.model.Mood
import com.cassie.oneday.ui.design.PrimaryActionButton
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.launch

internal fun moodDrawable(mood: Mood) = when (mood) {
    Mood.HAPPY -> R.drawable.mood_happy
    Mood.CALM -> R.drawable.mood_calm
    Mood.TIRED -> R.drawable.mood_tired
    Mood.SAD -> R.drawable.mood_sad
    Mood.ANGRY -> R.drawable.mood_angry
}

internal fun moodLabel(mood: Mood) = when (mood) {
    Mood.HAPPY -> Strings.moodHappy
    Mood.CALM -> Strings.moodCalm
    Mood.TIRED -> Strings.moodTired
    Mood.SAD -> Strings.moodSad
    Mood.ANGRY -> Strings.moodAngry
}

// Ports MoodTodayCard.swift's MoodTodayBadge: today's face at 22, or a dashed face until one is picked.
@Composable
fun MoodTodayBadge(modifier: Modifier = Modifier) {
    val entries by MoodHolder.store.entries.collectAsState()
    var showPicker by remember { mutableStateOf(false) }
    val today = entries[dayKey(System.currentTimeMillis())]
    val label = today?.let { "${Strings.moodSectionTitle}: ${moodLabel(it.mood)}" } ?: Strings.moodSectionTitle
    Box(
        modifier.size(44.dp).clickable(role = Role.Button) { showPicker = true }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (today != null) {
            Image(painterResource(moodDrawable(today.mood)), null, Modifier.size(22.dp))
        } else {
            DashedFace(Modifier.size(22.dp), OneDay.colors.inkFaint)
        }
    }
    if (showPicker) DailyCheckInSheet(onDismiss = { showPicker = false })
}

// SF Symbol face.dashed has no Material twin, so draw it: a dashed ring, two eyes and a smile.
@Composable
private fun DashedFace(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.085f
        val r = size.minDimension / 2 - stroke / 2
        val dash = (2 * Math.PI * r / 16).toFloat()
        drawCircle(color, r, style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash * 0.6f, dash * 0.4f))))
        val eye = size.minDimension * 0.07f
        drawCircle(color, eye, Offset(size.width * 0.36f, size.height * 0.4f))
        drawCircle(color, eye, Offset(size.width * 0.64f, size.height * 0.4f))
        drawArc(
            color, 20f, 140f, useCenter = false,
            topLeft = Offset(size.width * 0.3f, size.height * 0.36f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.4f, size.height * 0.34f),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

// Ports DailyCheckInSheet.swift: prompt, five faces with labels, the note once a face is picked,
// and Done. Picking a face no longer closes the sheet, so the note is reachable on the first visit.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyCheckInSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OneDay.colors.surface,
    ) {
        val entries by MoodHolder.store.entries.collectAsState()
        val scope = rememberCoroutineScope()
        DailyCheckIn(
            today = entries[dayKey(System.currentTimeMillis())],
            onPick = { MoodHolder.store.setMood(it) },
            onNote = { note -> scope.launch { MoodHolder.store.setNote(note) } },
            onDone = onDismiss,
        )
    }
}

@Composable
fun DailyCheckIn(today: MoodEntry?, onPick: (Mood) -> Unit, onNote: (String) -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.xl).padding(bottom = OneDaySpace.xl),
        verticalArrangement = Arrangement.spacedBy(OneDaySpace.l),
    ) {
        Text(Strings.moodPrompt, style = OneDayType.headline, color = OneDay.colors.ink)
        Row(horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
            Mood.entries.forEach { mood ->
                val state = when (today?.mood) {
                    null -> FaceState.IDLE
                    mood -> FaceState.SELECTED
                    else -> FaceState.DIMMED
                }
                MoodFaceButton(mood, state, Modifier.weight(1f)) { onPick(mood) }
            }
        }
        AnimatedVisibility(today != null) {
            Column(verticalArrangement = Arrangement.spacedBy(OneDaySpace.l)) {
                today?.let { entry ->
                    MoodNoteField(entry = entry, onCommit = onNote)
                }
                PrimaryActionButton(Strings.moodDone, onDone)
            }
        }
    }
}

private enum class FaceState { IDLE, SELECTED, DIMMED }

// Ports MoodFaceButton: the picked face grows to 1.08 with a brand ring and a check; the rest dim.
@Composable
private fun MoodFaceButton(mood: Mood, state: FaceState, modifier: Modifier, onClick: () -> Unit) {
    val c = OneDay.colors
    val selected = state == FaceState.SELECTED
    val scale by animateFloatAsState(if (selected) 1.08f else 1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "face")
    Column(
        modifier.defaultMinSize(minHeight = 44.dp).zIndex(if (selected) 1f else 0f)
            .alpha(if (state == FaceState.DIMMED) 0.8f else 1f)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = moodLabel(mood); this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.scale(scale)) {
            Box(
                Modifier.background(c.brand.copy(alpha = if (selected) 0.12f else 0f), CircleShape)
                    .border(1.5.dp, c.brand.copy(alpha = if (selected) 0.8f else 0f), CircleShape)
                    .padding(4.dp),
            ) {
                Image(painterResource(moodDrawable(mood)), null, Modifier.size(50.dp))
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(16.dp)
                        .background(c.brand, CircleShape).border(2.dp, c.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, null, Modifier.size(9.dp), tint = c.brandText)
                }
            }
        }
        Text(moodLabel(mood), style = OneDayType.micro, color = if (selected) c.brandText else c.inkSoft)
    }
}

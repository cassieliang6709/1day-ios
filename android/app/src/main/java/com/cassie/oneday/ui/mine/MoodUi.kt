package com.cassie.oneday.ui.mine

import android.Manifest
import android.content.pm.PackageManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.cassie.oneday.R
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.Mood
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType
import kotlinx.coroutines.launch
import java.util.Locale

internal fun moodDrawable(mood: Mood) = when (mood) {
    Mood.HAPPY -> R.drawable.mood_happy
    Mood.CALM -> R.drawable.mood_calm
    Mood.TIRED -> R.drawable.mood_tired
    Mood.SAD -> R.drawable.mood_sad
    Mood.ANGRY -> R.drawable.mood_angry
}

internal fun moodLabel(mood: Mood) = when (mood) {
    Mood.HAPPY -> Strings.pick("开心", "Happy")
    Mood.CALM -> Strings.pick("平静", "Calm")
    Mood.TIRED -> Strings.pick("累", "Tired")
    Mood.SAD -> Strings.pick("难过", "Sad")
    Mood.ANGRY -> Strings.pick("生气", "Angry")
}

// DESIGN.md "心情表情 MoodTodayBadge": 22pt image, 44 hit target, unset uses a dashed-face stand-in.
@Composable
fun MoodTodayBadge(modifier: Modifier = Modifier) {
    val entries by MoodHolder.store.entries.collectAsState()
    var showPicker by remember { mutableStateOf(false) }
    val today = entries[dayKey(System.currentTimeMillis())]
    Box(modifier.size(44.dp).clickable { showPicker = true }, contentAlignment = Alignment.Center) {
        if (today != null) {
            Image(painterResource(moodDrawable(today.mood)), moodLabel(today.mood), Modifier.size(22.dp))
        } else {
            Icon(Icons.Filled.Mood, Strings.pick("今天的心情", "Today's mood"), Modifier.size(22.dp), tint = OneDay.colors.inkFaint)
        }
    }
    if (showPicker) MoodPickerDialog(hadMoodOnOpen = today != null, onDismiss = { showPicker = false })
}

@Composable
private fun MoodPickerDialog(hadMoodOnOpen: Boolean, onDismiss: () -> Unit) {
    val entries by MoodHolder.store.entries.collectAsState()
    val today = entries[dayKey(System.currentTimeMillis())]
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(OneDayRadius.card))
                .background(OneDay.colors.surface).padding(OneDaySpace.xl),
            verticalArrangement = Arrangement.spacedBy(OneDaySpace.l),
        ) {
            Text(Strings.pick("今天感觉怎么样？", "How are you feeling today?"), style = OneDayType.headline, color = OneDay.colors.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(OneDaySpace.xs)) {
                Mood.entries.forEach { mood ->
                    val selected = today?.mood == mood
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .background(if (selected) OneDay.colors.brand.copy(alpha = 0.22f) else OneDay.colors.surfaceSoft)
                            .clickable {
                                MoodHolder.store.setMood(mood)
                                if (!hadMoodOnOpen) onDismiss()
                            },
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(moodDrawable(mood)), moodLabel(mood), Modifier.size(24.dp)) }
                }
            }
            if (today != null) {
                MoodNoteField(entry = today, onCommit = { note -> scope.launch { MoodHolder.store.setNote(note) } })
            }
        }
    }
}

@Composable
private fun MoodNoteField(entry: MoodEntry, onCommit: (String) -> Unit) {
    var text by remember(entry.day) { mutableStateOf(entry.note) }
    var textBeforeDictation by remember { mutableStateOf("") }
    val context = LocalContext.current
    val recognizer = remember { Dictation(context) }
    val isChinese = Strings.isChinese
    var isListening by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) recognizer.start(isChinese) else isListening = false
    }
    DisposableEffect(Unit) {
        recognizer.onResult = { spoken, final ->
            val joiner = if (textBeforeDictation.isEmpty() || isChinese) "" else " "
            text = (textBeforeDictation + joiner + spoken).take(120)
            if (final) { isListening = false; onCommit(text) }
        }
        onDispose { recognizer.release() }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OneDaySpace.s)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text(Strings.pick("写一句话（可选）", "One line about today (optional)")) },
            singleLine = true,
            textStyle = OneDayType.subhead,
            colors = TextFieldDefaults.colors(unfocusedContainerColor = OneDay.colors.surfaceSoft, focusedContainerColor = OneDay.colors.surfaceSoft),
        )
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(if (isListening) OneDay.colors.brand else OneDay.colors.surfaceSoft)
                .clickable {
                    if (isListening) {
                        recognizer.stop()
                        isListening = false
                        onCommit(text)
                    } else {
                        textBeforeDictation = text
                        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) { recognizer.start(isChinese); isListening = true }
                        else permission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                Strings.pick(if (isListening) "停止语音输入" else "语音输入", if (isListening) "Stop dictation" else "Dictate"),
                tint = if (isListening) OneDay.colors.onBrand else OneDay.colors.brandText,
            )
        }
    }
}

// Thin wrapper over SpeechRecognizer so MoodNoteField doesn't juggle the Android callback API directly.
private class Dictation(private val context: android.content.Context) {
    var onResult: (text: String, isFinal: Boolean) -> Unit = { _, _ -> }
    private var recognizer: SpeechRecognizer? = null

    fun start(chinese: Boolean) {
        release()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: android.os.Bundle) {
                val text = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                onResult(text, true)
            }
            override fun onPartialResults(partial: android.os.Bundle) {
                val text = partial.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                onResult(text, false)
            }
            override fun onError(error: Int) { onResult("", true) }
            override fun onReadyForSpeech(params: android.os.Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })
        val intent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (chinese) Locale.SIMPLIFIED_CHINESE.toLanguageTag() else Locale.US.toLanguageTag())
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        r.startListening(intent)
    }

    fun stop() { recognizer?.stopListening() }

    fun release() {
        recognizer?.destroy()
        recognizer = null
    }
}

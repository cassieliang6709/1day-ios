package com.cassie.oneday.ui.mine

import com.cassie.oneday.BuildConfig
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.i18n.Strings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

// Port of ios/AISetlog/Services/ClipPickService.swift: text tags only, no frames leave the phone (DESIGN.md §6.4).
@Serializable
private data class PickInput(
    val id: String, val day: String, val time: String, val seconds: Int, val faces: Int, val labels: List<String>,
)

@Serializable
private data class PickRequest(val clips: List<PickInput>, val targetSeconds: Int, val language: String, val device: String)

@Serializable
private data class PickResponse(val ids: List<String> = emptyList(), val title: String? = null)

data class PickResult(val clips: List<LocalClip>, val title: String?)

private const val TARGET_SECONDS = 30
private const val MAX_SENT_CLIPS = 60

suspend fun pickForMe(all: List<LocalClip>): PickResult = withContext(Dispatchers.IO) {
    val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
    val recent = all.filter { it.recordedAt >= weekAgo }
    val pool = recent.ifEmpty { all }
    aiPick(pool) ?: PickResult(randomFill(pool), null)
}

private suspend fun aiPick(pool: List<LocalClip>): PickResult? {
    if (pool.isEmpty()) return null
    val zone = ZoneId.systemDefault()
    val sent = pool.sortedByDescending { it.recordedAt }.take(MAX_SENT_CLIPS).sortedBy { it.recordedAt }
    val inputs = sent.map { clip ->
        val t = Instant.ofEpochMilli(clip.recordedAt).atZone(zone)
        PickInput(
            id = clip.id,
            day = "%02d-%02d".format(t.monthValue, t.dayOfMonth),
            time = "%02d:%02d".format(t.hour, t.minute),
            seconds = durationSeconds(clip),
            faces = 0,
            labels = emptyList(),
        )
    }
    val response = runCatching { requestPick(inputs) }.getOrNull() ?: return null
    val byId = sent.associateBy { it.id }
    val picked = response.ids.mapNotNull { byId[it] }
    if (picked.isEmpty()) return null
    val title = response.title?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
    return PickResult(picked, title)
}

private suspend fun requestPick(clips: List<PickInput>): PickResponse? = withContext(Dispatchers.IO) {
    val json = Json { ignoreUnknownKeys = true }
    val body = PickRequest(
        clips = clips,
        targetSeconds = TARGET_SECONDS,
        language = if (Strings.isChinese) "zh" else "en",
        device = android.os.Build.MODEL ?: "android",
    )
    val payload = json.encodeToString(PickRequest.serializer(), body).toRequestBody("application/json".toMediaType())
    val token = runCatching { OneDayApp.instance.api.token() }.getOrNull()
    val request = Request.Builder().url(BuildConfig.PICK_URL).post(payload)
        .apply { if (token != null) header("authorization", "Bearer $token") }
        .build()
    val client = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build()
    client.newCall(request).execute().use { resp ->
        if (resp.code != 200) return@withContext null
        runCatching { json.decodeFromString(PickResponse.serializer(), resp.body?.string().orEmpty()) }.getOrNull()
    }
}

private fun randomFill(pool: List<LocalClip>): List<LocalClip> {
    var total = 0.0
    val picks = mutableListOf<LocalClip>()
    for (clip in pool.shuffled()) {
        if (total >= TARGET_SECONDS) break
        picks += clip
        total += durationSeconds(clip)
    }
    return picks.sortedBy { it.recordedAt }
}

private fun durationSeconds(clip: LocalClip): Int = ClipDurationCache.seconds(OneDayApp.instance.library.file(clip))

package com.cassie.oneday.media

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.ApiFailure
import com.cassie.oneday.api.Ids
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

// Uploads one kept clip to one room with WorkManager retries, matching 1day-prompts step 5:
// RoomApi.uploadClip(..., takeId) with a fresh takeId only when I already have a clip for that day.
class ClipUploadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = OneDayApp.instance
        val clipId = inputData.getString(KEY_CLIP_ID) ?: return Result.failure()
        val roomCode = inputData.getString(KEY_ROOM_CODE) ?: return Result.failure()
        val clip = app.library.clips.value.firstOrNull { it.id == clipId } ?: return Result.success()
        if (clip.sentTo.contains(roomCode)) return Result.success()
        val file = app.library.file(clip)
        if (!file.exists()) return Result.failure()
        val authorId = app.account.authorId ?: return Result.retry()
        val authorName = app.account.displayName.value

        return try {
            val room = app.rooms.fetchRoom(roomCode)
            val zone = ZoneId.systemDefault()
            val startMillis = room.startDate ?: clip.recordedAt
            val day = Ids.dayIndex(startMillis, Instant.ofEpochMilli(clip.recordedAt), zone)
            val alreadyMine = app.rooms.clips(roomCode).any { it.day == day && it.authorID == authorId }
            val takeId = if (alreadyMine) Ids.upperUuid() else null
            app.rooms.uploadClip(
                code = roomCode,
                day = day,
                authorId = authorId,
                authorName = authorName,
                file = file,
                recordedAt = clip.recordedAt,
                overlayText = clip.overlayText,
                captionsJson = clip.captionsJson,
                takeId = takeId,
            )
            app.library.update(clipId) { it.copy(sentTo = it.sentTo + roomCode) }
            Result.success()
        } catch (e: ApiFailure.Unavailable) {
            Result.retry()
        } catch (e: ApiFailure) {
            Result.failure()
        }
    }

    companion object {
        private const val KEY_CLIP_ID = "clipId"
        private const val KEY_ROOM_CODE = "roomCode"

        fun enqueue(context: Context, clipId: String, roomCode: String) {
            val request = OneTimeWorkRequestBuilder<ClipUploadWorker>()
                .setInputData(workDataOf(KEY_CLIP_ID to clipId, KEY_ROOM_CODE to roomCode))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("upload-$clipId-$roomCode", ExistingWorkPolicy.KEEP, request)
        }
    }
}

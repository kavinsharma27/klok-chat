package com.klokchat.api.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.klokchat.api.KlokChatApplication
import kotlinx.coroutines.delay

class VideoPollingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val baseUrl = inputData.getString(KEY_BASE_URL) ?: return Result.failure()
        val profileId = inputData.getString(KEY_PROFILE_ID) ?: return Result.failure()
        val interactionId = inputData.getString(KEY_INTERACTION_ID) ?: return Result.failure()

        val container = (applicationContext as KlokChatApplication).container
        val apiKey = container.keyVault.getDecryptedKeys(profileId).firstOrNull()?.secret
            ?: return Result.failure(workDataOf(KEY_ERROR to "Missing API key"))

        repeat(36) { // up to ~3 minutes (36 * 5s)
            val status = runCatching {
                container.videoClient.pollVideoStatus(baseUrl, apiKey, interactionId)
            }.getOrElse {
                return Result.retry()
            }
            when (status.status.lowercase()) {
                "completed", "succeeded" -> {
                    return Result.success(workDataOf(KEY_VIDEO_URI to (status.videoUri ?: "")))
                }
                "failed", "cancelled" -> {
                    return Result.failure(workDataOf(KEY_ERROR to (status.errorDetail ?: "Video generation failed")))
                }
                else -> {
                    setProgress(workDataOf(KEY_STATUS to "Rendering (${status.status})..."))
                    delay(5_000L)
                }
            }
        }
        return Result.failure(workDataOf(KEY_ERROR to "Video generation timed out"))
    }

    companion object {
        const val KEY_BASE_URL = "base_url"
        const val KEY_PROFILE_ID = "profile_id"
        const val KEY_INTERACTION_ID = "interaction_id"
        const val KEY_VIDEO_URI = "video_uri"
        const val KEY_STATUS = "status"
        const val KEY_ERROR = "error"
    }
}

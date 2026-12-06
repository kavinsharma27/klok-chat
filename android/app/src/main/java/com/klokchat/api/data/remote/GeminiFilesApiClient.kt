package com.klokchat.api.data.remote

import android.content.Context
import android.net.Uri
import com.klokchat.api.domain.model.AiError
import com.klokchat.api.domain.model.AttachmentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source

/**
 * Streams large files (15 MB - 2 GB) to the Gemini Files API without loading them
 * into Android heap memory. Tracks the 48-hour expiration window.
 */
class GeminiFilesApiClient(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun uploadAttachment(
        baseUrl: String,
        apiKey: String,
        attachment: AttachmentItem
    ): AttachmentItem = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val initMeta = buildJsonObject {
            putJsonObject("file") {
                put("display_name", attachment.displayName)
            }
        }

        // Step 1: Initiate resumable upload session
        val initReq = Request.Builder()
            .url("$cleanBase/upload/v1beta/files")
            .header("x-goog-api-key", apiKey)
            .header("X-Goog-Upload-Protocol", "resumable")
            .header("X-Goog-Upload-Command", "start")
            .header("X-Goog-Upload-Header-Content-Length", attachment.sizeBytes.toString())
            .header("X-Goog-Upload-Header-Content-Type", attachment.mimeType)
            .post(initMeta.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val uploadUrl = httpClient.newCall(initReq).execute().use { resp ->
            if (!resp.isSuccessful) throw mapHttpError(resp.code, resp.body?.string().orEmpty())
            resp.header("X-Goog-Upload-URL")
                ?: throw AiError.NetworkFailure("Missing X-Goog-Upload-URL header from Files API")
        }

        // Step 2: Stream file bytes directly from ContentResolver (zero full-file heap allocation)
        val uri = Uri.parse(attachment.uriString)
        val streamingBody = object : RequestBody() {
            override fun contentType(): MediaType = attachment.mimeType.toMediaType()
            override fun contentLength(): Long = attachment.sizeBytes
            override fun writeTo(sink: BufferedSink) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    sink.writeAll(input.source())
                } ?: throw AiError.NetworkFailure("Unable to open attachment stream")
            }
        }

        val uploadReq = Request.Builder()
            .url(uploadUrl)
            .header("X-Goog-Upload-Offset", "0")
            .header("X-Goog-Upload-Command", "upload, finalize")
            .post(streamingBody)
            .build()

        httpClient.newCall(uploadReq).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw mapHttpError(resp.code, bodyStr)
            val fileObj = json.parseToJsonElement(bodyStr).jsonObject["file"]?.jsonObject
            val fileUri = fileObj?.get("uri")?.jsonPrimitive?.contentOrNull
                ?: throw AiError.NetworkFailure("Files API did not return file.uri")
            attachment.copy(
                uploadedFileUri = fileUri,
                fileExpiresAtMillis = System.currentTimeMillis() + FORTY_EIGHT_HOURS_MS
            )
        }
    }

    companion object {
        private const val FORTY_EIGHT_HOURS_MS = 48L * 60L * 60L * 1000L
    }
}

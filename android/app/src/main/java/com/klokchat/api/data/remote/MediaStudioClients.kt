package com.klokchat.api.data.remote

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.klokchat.api.domain.model.AiError
import com.klokchat.api.domain.model.ImageGenerationConfig
import com.klokchat.api.domain.model.VideoGenerationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID

data class ImageGenerationResult(
    val localFilePath: String,
    val captionText: String
)

/**
 * Image Studio client targeting gemini-nano-banana-2.1.
 * Strict guard: NEVER serializes temperature, topP, topK, seed, or logprobs.
 */
class ImageStudioClient(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun generateImage(
        baseUrl: String,
        apiKey: String,
        prompt: String,
        config: ImageGenerationConfig
    ): ImageGenerationResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val url = "$cleanBase/v1beta/models/gemini-nano-banana-2.1:generateContent"
        val payload = buildImagePayload(prompt, config)

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw mapHttpError(resp.code, raw)
            val root = json.parseToJsonElement(raw).jsonObject
            val candidate = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                ?: throw AiError.NetworkFailure("No image candidate returned")

            val finishReason = candidate["finishReason"]?.jsonPrimitive?.contentOrNull
            if (finishReason == "SAFETY" || finishReason == "PROHIBITED_CONTENT") {
                throw AiError.SafetyBlocked(finishReason)
            }

            var savedPath: String? = null
            val textBuilder = StringBuilder()
            val parts = candidate["content"]?.jsonObject?.get("parts")?.jsonArray
            parts?.forEach { elem ->
                val obj = elem.jsonObject
                obj["text"]?.jsonPrimitive?.contentOrNull?.let { textBuilder.append(it) }
                val inlineData = obj["inlineData"]?.jsonObject
                val b64 = inlineData?.get("data")?.jsonPrimitive?.contentOrNull
                if (b64 != null && savedPath == null) {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    val outFile = File(context.filesDir, "img_${UUID.randomUUID()}.png")
                    outFile.writeBytes(bytes)
                    savedPath = outFile.absolutePath
                }
            }
            ImageGenerationResult(
                localFilePath = savedPath ?: throw AiError.NetworkFailure("Model returned text without image bytes: $textBuilder"),
                captionText = textBuilder.toString().ifBlank { "Generated (${config.resolution}, ${config.aspectRatio})" }
            )
        }
    }

    internal fun buildImagePayload(prompt: String, config: ImageGenerationConfig): JsonObject = buildJsonObject {
        putJsonArray("contents") {
            addJsonObject {
                put("role", "user")
                putJsonArray("parts") {
                    config.referenceImageUris.take(14).forEach { uriStr ->
                        runCatching {
                            context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { s ->
                                val b64 = Base64.encodeToString(s.readBytes(), Base64.NO_WRAP)
                                addJsonObject {
                                    putJsonObject("inlineData") {
                                        put("mimeType", "image/jpeg")
                                        put("data", b64)
                                    }
                                }
                            }
                        }
                    }
                    addJsonObject { put("text", prompt) }
                }
            }
        }
        // NOTE: temperature, topP, topK, seed, and logprobs are intentionally omitted.
        putJsonObject("generationConfig") {
            putJsonArray("responseModalities") {
                add(kotlinx.serialization.json.JsonPrimitive("TEXT"))
                add(kotlinx.serialization.json.JsonPrimitive("IMAGE"))
            }
            putJsonObject("imageConfig") {
                put("aspectRatio", config.aspectRatio)
                put("imageSize", config.resolution)
            }
            putJsonObject("thinkingConfig") {
                put("thinkingLevel", config.thinkingLevel.apiValue)
            }
        }
    }
}

data class VideoInteractionStatus(
    val interactionId: String,
    val status: String,
    val videoUri: String? = null,
    val errorDetail: String? = null
)

/**
 * Video Studio client targeting gemini-omni-1.2-flash via the Interactions API.
 * Enforces URI delivery (avoiding Android OOM) and 3-10s max cap for keyframe interpolation.
 */
class VideoInteractionsClient(
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun startVideoGeneration(
        baseUrl: String,
        apiKey: String,
        prompt: String,
        config: VideoGenerationConfig
    ): VideoInteractionStatus = withContext(Dispatchers.IO) {
        val safeConfig = config.validated()
        val payload = buildVideoInteractionPayload(prompt, safeConfig)
        val cleanBase = baseUrl.trimEnd('/')
        val request = Request.Builder()
            .url("$cleanBase/v1beta/interactions")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw mapHttpError(resp.code, raw)
            parseInteractionStatus(raw)
        }
    }

    suspend fun pollVideoStatus(
        baseUrl: String,
        apiKey: String,
        interactionId: String
    ): VideoInteractionStatus = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val request = Request.Builder()
            .url("$cleanBase/v1beta/interactions/$interactionId")
            .header("x-goog-api-key", apiKey)
            .get()
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw mapHttpError(resp.code, raw)
            parseInteractionStatus(raw)
        }
    }

    internal fun buildVideoInteractionPayload(prompt: String, config: VideoGenerationConfig): JsonObject {
        val safe = config.validated()
        return buildJsonObject {
            put("model", "gemini-omni-1.2-flash")
            put("input", prompt)
            put("background", true)
            putJsonObject("generationConfig") {
                put("delivery", "uri")
                put("durationSeconds", safe.durationSeconds)
                put("aspectRatio", safe.aspectRatio)
            }
        }
    }

    private fun parseInteractionStatus(raw: String): VideoInteractionStatus {
        val root = json.parseToJsonElement(raw).jsonObject
        val id = root["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val status = root["status"]?.jsonPrimitive?.contentOrNull ?: "in_progress"
        val videoUri = root["outputs"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("uri")?.jsonPrimitive?.contentOrNull
        val error = root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        return VideoInteractionStatus(id, status, videoUri, error)
    }
}

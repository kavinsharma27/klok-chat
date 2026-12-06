package com.klokchat.api.data.remote

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.klokchat.api.domain.model.AiError
import com.klokchat.api.domain.model.AttachmentItem
import com.klokchat.api.domain.model.ChatMessage
import com.klokchat.api.domain.model.Formatters
import com.klokchat.api.domain.model.GroundingSource
import com.klokchat.api.domain.model.MessageRole
import com.klokchat.api.domain.model.StreamChunk
import com.klokchat.api.domain.model.ThinkingLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class ChatCompletionRequest(
    val baseUrl: String,
    val apiKey: String,
    val modelId: String,
    val systemPrompt: String,
    val history: List<ChatMessage>,
    val attachments: List<AttachmentItem>,
    val thinkingLevel: ThinkingLevel,
    val enableSearchGrounding: Boolean
)

interface AiProviderClient {
    fun streamChat(request: ChatCompletionRequest): Flow<StreamChunk>
}

class GeminiNativeClient(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val json: Json
) : AiProviderClient {

    override fun streamChat(request: ChatCompletionRequest): Flow<StreamChunk> = flow {
        val cleanBase = request.baseUrl.trimEnd('/').removeSuffix("/v1beta")
        val url = "$cleanBase/v1beta/models/${request.modelId}:streamGenerateContent?alt=sse"
        val payload = buildRequestBody(request)

        val httpReq = Request.Builder()
            .url(url)
            .header("x-goog-api-key", request.apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(httpReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw mapHttpError(resp.code, resp.body?.string().orEmpty())
            }
            val source = resp.body?.source() ?: throw AiError.NetworkFailure("Empty SSE response")
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                val data = SseParsers.sseData(line) ?: continue
                SseParsers.parseGeminiEvent(json, data).forEach { emit(it) }
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun buildRequestBody(req: ChatCompletionRequest): JsonObject = buildJsonObject {
        if (req.systemPrompt.isNotBlank()) {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    addJsonObject { put("text", req.systemPrompt) }
                }
            }
        }
        putJsonArray("contents") {
            req.history.forEachIndexed { index, msg ->
                val isLatestUser = index == req.history.lastIndex && msg.role == MessageRole.USER
                addJsonObject {
                    put("role", if (msg.role == MessageRole.ASSISTANT) "model" else "user")
                    putJsonArray("parts") {
                        if (isLatestUser) {
                            req.attachments.forEach { att ->
                                if (att.uploadedFileUri != null) {
                                    addJsonObject {
                                        putJsonObject("fileData") {
                                            put("mimeType", att.mimeType)
                                            put("fileUri", att.uploadedFileUri)
                                        }
                                    }
                                } else {
                                    encodeInlineAttachment(att)?.let { base64 ->
                                        addJsonObject {
                                            putJsonObject("inlineData") {
                                                put("mimeType", att.mimeType)
                                                put("data", base64)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        addJsonObject { put("text", msg.text) }
                    }
                }
            }
        }
        putJsonObject("generationConfig") {
            putJsonObject("thinkingConfig") {
                put("thinkingLevel", req.thinkingLevel.apiValue)
                put("includeThoughts", true)
            }
        }
        if (req.enableSearchGrounding) {
            putJsonArray("tools") {
                addJsonObject { putJsonObject("googleSearch") {} }
            }
        }
    }

    private fun encodeInlineAttachment(att: AttachmentItem): String? {
        if (att.requiresFilesApi) return null
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(att.uriString))?.use { stream ->
                Base64.encodeToString(stream.readBytes(), Base64.NO_WRAP)
            }
        }.getOrNull()
    }
}

class OpenAiCompatibleClient(
    private val httpClient: OkHttpClient,
    private val json: Json
) : AiProviderClient {

    override fun streamChat(request: ChatCompletionRequest): Flow<StreamChunk> = flow {
        val url = Formatters.buildOpenAiEndpoint(request.baseUrl, "chat/completions")

        val body = buildJsonObject {
            put("model", request.modelId)
            put("stream", true)
            putJsonObject("stream_options") { put("include_usage", true) }
            putJsonArray("messages") {
                if (request.systemPrompt.isNotBlank()) {
                    addJsonObject {
                        put("role", "system")
                        put("content", request.systemPrompt)
                    }
                }
                request.history.forEach { msg ->
                    addJsonObject {
                        put("role", if (msg.role == MessageRole.ASSISTANT) "assistant" else "user")
                        put("content", msg.text)
                    }
                }
            }
        }

        val httpReq = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${request.apiKey}")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(httpReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw mapHttpError(resp.code, resp.body?.string().orEmpty())
            }
            val source = resp.body?.source() ?: throw AiError.NetworkFailure("Empty SSE response")
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                val data = SseParsers.sseData(line) ?: continue
                SseParsers.parseOpenAiEvent(json, data).forEach { emit(it) }
                if (data == "[DONE]") break
            }
        }
    }.flowOn(Dispatchers.IO)
}

internal val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

/**
 * Pure SSE event parsers, kept separate from the HTTP clients so the streaming
 * protocol can be unit tested without a network call or API key.
 */
object SseParsers {

    /** Returns the payload of an SSE `data:` line, or null for keep-alives and comments. */
    fun sseData(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return null
        val data = trimmed.removePrefix("data:").trim()
        return data.ifBlank { null }
    }

    fun parseGeminiEvent(json: Json, data: String): List<StreamChunk> {
        val root = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull()
            ?: return emptyList()
        val out = mutableListOf<StreamChunk>()
        val candidates = root["candidates"]?.jsonArray ?: JsonArray(emptyList())
        val first = candidates.firstOrNull()?.jsonObject
        val parts = first?.get("content")?.jsonObject?.get("parts")?.jsonArray
        parts?.forEach { elem ->
            val obj = elem.jsonObject
            val text = obj["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val isThought = obj["thought"]?.jsonPrimitive?.booleanOrNull == true
            if (text.isNotEmpty()) {
                out += if (isThought) StreamChunk.ThinkingDelta(text) else StreamChunk.ContentDelta(text)
            }
        }

        val groundingChunks = first?.get("groundingMetadata")?.jsonObject
            ?.get("groundingChunks")?.jsonArray
        if (groundingChunks != null && groundingChunks.isNotEmpty()) {
            val sources = groundingChunks.mapNotNull { chunk ->
                val web = chunk.jsonObject["web"]?.jsonObject ?: return@mapNotNull null
                val url = web["uri"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val title = web["title"]?.jsonPrimitive?.contentOrNull ?: url
                GroundingSource(title = title, url = url)
            }
            if (sources.isNotEmpty()) out += StreamChunk.Citations(sources)
        }

        root["usageMetadata"]?.jsonObject?.let { usage ->
            val prompt = usage["promptTokenCount"]?.jsonPrimitive?.intOrNull ?: 0
            val candidatesTokens = usage["candidatesTokenCount"]?.jsonPrimitive?.intOrNull ?: 0
            val thoughts = usage["thoughtsTokenCount"]?.jsonPrimitive?.intOrNull ?: 0
            if (prompt > 0 || candidatesTokens > 0 || thoughts > 0) {
                out += StreamChunk.UsageReport(promptTokens = prompt, outputTokens = candidatesTokens + thoughts)
            }
        }

        first?.get("finishReason")?.jsonPrimitive?.contentOrNull?.let { finish ->
            if (finish == "SAFETY" || finish == "PROHIBITED_CONTENT") throw AiError.SafetyBlocked(finish)
            if (finish != "STOP") out += StreamChunk.Finished(finish)
        }
        return out
    }

    fun parseOpenAiEvent(json: Json, data: String): List<StreamChunk> {
        if (data == "[DONE]") return listOf(StreamChunk.Finished("STOP"))
        val parsed = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull()
            ?: return emptyList()
        val out = mutableListOf<StreamChunk>()
        val delta = parsed["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("delta")?.jsonObject
        val reasoning = delta?.get("reasoning_content")?.jsonPrimitive?.contentOrNull.orEmpty()
        val content = delta?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
        if (reasoning.isNotEmpty()) out += StreamChunk.ThinkingDelta(reasoning)
        if (content.isNotEmpty()) out += StreamChunk.ContentDelta(content)

        parsed["usage"]?.jsonObject?.let { usage ->
            val prompt = usage["prompt_tokens"]?.jsonPrimitive?.intOrNull ?: 0
            val completion = usage["completion_tokens"]?.jsonPrimitive?.intOrNull ?: 0
            if (prompt > 0 || completion > 0) {
                out += StreamChunk.UsageReport(promptTokens = prompt, outputTokens = completion)
            }
        }
        return out
    }
}

internal fun mapHttpError(code: Int, body: String): AiError = when (code) {
    401, 403 -> if (body.contains("billing", ignoreCase = true)) {
        AiError.BillingRequired()
    } else {
        AiError.InvalidKey("HTTP $code: Authentication failed. Verify your API key.")
    }
    429 -> AiError.QuotaExceeded()
    402 -> AiError.BillingRequired()
    else -> AiError.NetworkFailure("HTTP $code: ${body.take(200)}")
}

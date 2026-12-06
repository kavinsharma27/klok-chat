package com.klokchat.api.data.remote

import com.klokchat.api.domain.model.Formatters
import com.klokchat.api.domain.model.ModelSpec
import com.klokchat.api.domain.model.ModelTestResult
import com.klokchat.api.domain.model.ModelTier
import com.klokchat.api.domain.model.ProviderProfile
import com.klokchat.api.domain.model.ProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Performs a lightweight ping against the provider endpoint for a specific model,
 * returning exact measured latency and clear Success / Error status.
 */
class ModelProbeClient(private val httpClient: OkHttpClient) {

    suspend fun probeModel(
        profile: ProviderProfile,
        apiKey: String?,
        model: ModelSpec
    ): ModelTestResult = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        if (apiKey.isNullOrBlank()) {
            val elapsed = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            return@withContext ModelTestResult(
                isTesting = false,
                isSuccess = false,
                message = "Error 401: API key missing for ${profile.name}",
                latencyMs = elapsed
            )
        }
        if (profile.type == ProviderType.GEMINI_NATIVE && model.tier == ModelTier.PAID && !profile.hasPaidBilling) {
            val elapsed = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            return@withContext ModelTestResult(
                isTesting = false,
                isSuccess = false,
                message = "Error 402: Paid billing disabled in Settings",
                latencyMs = elapsed
            )
        }

        val httpRequest = when (profile.type) {
            ProviderType.GEMINI_NATIVE -> {
                val cleanBase = profile.baseUrl.trimEnd('/').removeSuffix("/v1beta")
                val url = "$cleanBase/v1beta/models/${model.id}:generateContent"
                val payload = buildJsonObject {
                    putJsonArray("contents") {
                        addJsonObject {
                            put("role", "user")
                            putJsonArray("parts") { addJsonObject { put("text", "ping") } }
                        }
                    }
                    putJsonObject("generationConfig") { put("maxOutputTokens", 4) }
                }
                Request.Builder()
                    .url(url)
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }
            ProviderType.OPENAI_COMPATIBLE -> {
                val url = Formatters.buildOpenAiEndpoint(profile.baseUrl, "chat/completions")
                val payload = buildJsonObject {
                    put("model", model.id)
                    put("max_tokens", 4)
                    putJsonArray("messages") {
                        addJsonObject {
                            put("role", "user")
                            put("content", "ping")
                        }
                    }
                }
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $apiKey")
                    .header("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }
        }

        runCatching {
            httpClient.newCall(httpRequest).execute().use { resp ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                if (resp.isSuccessful) {
                    ModelTestResult(
                        isTesting = false,
                        isSuccess = true,
                        message = "Success • HTTP ${resp.code}",
                        latencyMs = elapsedMs
                    )
                } else {
                    val snippet = resp.body?.string().orEmpty().replace(Regex("\\s+"), " ").take(64)
                    ModelTestResult(
                        isTesting = false,
                        isSuccess = false,
                        message = "Error ${resp.code}${if (snippet.isNotBlank()) ": $snippet" else ""}",
                        latencyMs = elapsedMs
                    )
                }
            }
        }.getOrElse { err ->
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            ModelTestResult(
                isTesting = false,
                isSuccess = false,
                message = "Error: ${err.message?.take(64) ?: "Network failure"}",
                latencyMs = elapsedMs
            )
        }
    }
}

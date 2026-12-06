package com.klokchat.api.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID

enum class ProviderType {
    GEMINI_NATIVE,
    OPENAI_COMPATIBLE
}

enum class ModelTier {
    FREE,
    PAID
}

enum class AppMode(val label: String) {
    CHAT("Chat"),
    CODE("Code"),
    IMAGE("Image"),
    VIDEO("Video"),
    LIVE("Live")
}

enum class ThinkingLevel(val apiValue: String, val label: String) {
    MINIMAL("minimal", "Minimal"),
    LOW("low", "Low"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High")
}

data class ProviderPresetMeta(
    val id: String,
    val name: String,
    val type: ProviderType,
    val baseUrl: String,
    val defaultModelId: String,
    val iconSlug: String,
    val fallbackIconSlug: String? = null,
    val domain: String,
    val abbr: String
)

object ProviderPresetCatalog {
    val presets: List<ProviderPresetMeta> = listOf(
        ProviderPresetMeta(
            id = "google",
            name = "Google AI Studio",
            type = ProviderType.GEMINI_NATIVE,
            baseUrl = "https://generativelanguage.googleapis.com",
            defaultModelId = "gemini-4-hydrogen",
            iconSlug = "gemini-color",
            domain = "aistudio.google.com",
            abbr = "AI"
        ),
        ProviderPresetMeta(
            id = "openai",
            name = "ChatGPT (OpenAI)",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.openai.com/v1",
            defaultModelId = "gpt-4.1-mini",
            iconSlug = "openai",
            domain = "openai.com",
            abbr = "OA"
        ),
        ProviderPresetMeta(
            id = "anthropic",
            name = "Claude (Anthropic)",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.anthropic.com/v1",
            defaultModelId = "claude-sonnet-4",
            iconSlug = "claude-color",
            domain = "claude.ai",
            abbr = "CL"
        ),
        ProviderPresetMeta(
            id = "deepseek",
            name = "DeepSeek",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.deepseek.com/v1",
            defaultModelId = "deepseek-chat",
            iconSlug = "deepseek-color",
            domain = "deepseek.com",
            abbr = "DS"
        ),
        ProviderPresetMeta(
            id = "mistral",
            name = "Mistral",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.mistral.ai/v1",
            defaultModelId = "mistral-large-latest",
            iconSlug = "mistral-color",
            domain = "mistral.ai",
            abbr = "MS"
        ),
        ProviderPresetMeta(
            id = "nvidia",
            name = "Nvidia (NIM)",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://integrate.api.nvidia.com/v1",
            defaultModelId = "meta/llama-3.3-70b-instruct",
            iconSlug = "nvidia-color",
            domain = "build.nvidia.com",
            abbr = "NV"
        ),
        ProviderPresetMeta(
            id = "openrouter",
            name = "OpenRouter",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://openrouter.ai/api/v1",
            defaultModelId = "openai/gpt-4o-mini",
            iconSlug = "openrouter",
            domain = "openrouter.ai",
            abbr = "OR"
        ),
        ProviderPresetMeta(
            id = "qwen",
            name = "Qwen (Alibaba)",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1",
            defaultModelId = "qwen-plus",
            iconSlug = "qwen-color",
            domain = "qwen.ai",
            abbr = "QW"
        ),
        ProviderPresetMeta(
            id = "zai",
            name = "Z.ai (GLM)",
            type = ProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.z.ai/api/paas/v4/v1",
            defaultModelId = "glm-4.5",
            iconSlug = "zai",
            fallbackIconSlug = "zhipu-color",
            domain = "z.ai",
            abbr = "Z"
        )
    )

    val addScreenOrder: List<ProviderPresetMeta> = listOf(
        "openai", "anthropic", "google", "nvidia", "deepseek", "qwen", "mistral", "openrouter", "zai"
    ).mapNotNull { id -> presets.firstOrNull { it.id == id } }

    fun findById(id: String): ProviderPresetMeta? = presets.firstOrNull { it.id == id }
}

@Serializable
data class ModelSpec(
    val id: String,
    val displayName: String,
    val providerId: String,
    val providerType: ProviderType,
    val tier: ModelTier,
    val supportedModes: Set<AppMode>,
    val defaultThinking: ThinkingLevel = ThinkingLevel.LOW,
    val notes: String = ""
)

data class ModelTestResult(
    val isTesting: Boolean = false,
    val isSuccess: Boolean? = null,
    val message: String = "",
    val latencyMs: Long? = null
)

object ModelCatalog {
    val defaults: List<ModelSpec> = listOf(
        ModelSpec(
            id = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            providerId = "google",
            providerType = ProviderType.GEMINI_NATIVE,
            tier = ModelTier.FREE,
            supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
            defaultThinking = ThinkingLevel.LOW,
            notes = "Fast 1M-context everyday chat & coding (Free tier)"
        ),
        ModelSpec(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            providerId = "google",
            providerType = ProviderType.GEMINI_NATIVE,
            tier = ModelTier.FREE,
            supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
            defaultThinking = ThinkingLevel.MINIMAL,
            notes = "Low-latency assistant (Free tier)"
        ),
        ModelSpec(
            id = "gemini-4-carbon",
            displayName = "Gemini 4 Carbon",
            providerId = "google",
            providerType = ProviderType.GEMINI_NATIVE,
            tier = ModelTier.PAID,
            supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
            defaultThinking = ThinkingLevel.MEDIUM,
            notes = "Deep software engineering & reasoning (Paid)"
        ),
        ModelSpec(
            id = "gemini-nano-banana-2.1",
            displayName = "Nano Banana 2.1",
            providerId = "google",
            providerType = ProviderType.GEMINI_NATIVE,
            tier = ModelTier.PAID,
            supportedModes = setOf(AppMode.IMAGE),
            defaultThinking = ThinkingLevel.MEDIUM,
            notes = "1K/2K/4K image studio, up to 14 reference images"
        ),
        ModelSpec(
            id = "gemini-omni-1.2-flash",
            displayName = "Gemini Omni 1.2 Flash",
            providerId = "google",
            providerType = ProviderType.GEMINI_NATIVE,
            tier = ModelTier.PAID,
            supportedModes = setOf(AppMode.VIDEO),
            defaultThinking = ThinkingLevel.MINIMAL,
            notes = "3-15s video with native audio via Interactions API"
        ),
        ModelSpec(
            id = "gemini-4-live",
            displayName = "Gemini 4 Live",
            providerId = "google",
            providerType = ProviderType.GEMINI_NATIVE,
            tier = ModelTier.PAID,
            supportedModes = setOf(AppMode.LIVE),
            defaultThinking = ThinkingLevel.MINIMAL,
            notes = "Real-time bidirectional voice & Live Translate"
        ),
        ModelSpec(
            id = "gpt-4.1-mini",
            displayName = "GPT-4.1 Mini",
            providerId = "openai",
            providerType = ProviderType.OPENAI_COMPATIBLE,
            tier = ModelTier.PAID,
            supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
            notes = "OpenAI /v1 compatible chat & coding"
        ),
        ModelSpec(
            id = "claude-sonnet-4",
            displayName = "Claude Sonnet 4",
            providerId = "anthropic",
            providerType = ProviderType.OPENAI_COMPATIBLE,
            tier = ModelTier.PAID,
            supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
            notes = "Anthropic coding & analysis"
        ),
        ModelSpec(
            id = "deepseek-chat",
            displayName = "DeepSeek Chat",
            providerId = "deepseek",
            providerType = ProviderType.OPENAI_COMPATIBLE,
            tier = ModelTier.FREE,
            supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
            notes = "DeepSeek /v1 reasoning endpoint"
        ),
        ModelSpec(
            id = "qwen-plus",
            displayName = "Qwen Plus",
            providerId = "qwen",
            providerType = ProviderType.OPENAI_COMPATIBLE,
            tier = ModelTier.FREE,
            supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
            notes = "Alibaba DashScope OpenAI-compatible"
        ),
        ModelSpec(
            id = "meta/llama-3.3-70b-instruct",
            displayName = "Llama 3.3 70B (NIM)",
            providerId = "nvidia",
            providerType = ProviderType.OPENAI_COMPATIBLE,
            tier = ModelTier.FREE,
            supportedModes = setOf(AppMode.CHAT, AppMode.CODE),
            notes = "Nvidia NIM /v1 endpoint"
        )
    )
}

@Serializable
data class ProviderProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: ProviderType,
    val baseUrl: String,
    val customModelId: String = "",
    val hasPaidBilling: Boolean = false,
    val isActive: Boolean = false
)

@Serializable
data class StoredKeyMeta(
    val keyId: String,
    val label: String,
    val maskedPreview: String
)

@Serializable
data class Persona(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val systemPrompt: String,
    val iconLabel: String = "AI"
)

data class AttachmentItem(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val pageCount: Int? = null,
    val estimatedTokens: Int = 0,
    val uploadedFileUri: String? = null,
    val fileExpiresAtMillis: Long? = null
) {
    val requiresFilesApi: Boolean
        get() = sizeBytes > 15L * 1024L * 1024L

    fun isRemoteUriExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        uploadedFileUri != null && fileExpiresAtMillis != null && nowMillis >= fileExpiresAtMillis
}

data class GroundingSource(
    val title: String,
    val url: String
)

enum class MessageRole { USER, ASSISTANT, SYSTEM }

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sessionId: String,
    val role: MessageRole,
    val text: String,
    val thinkingText: String = "",
    val attachments: List<AttachmentItem> = emptyList(),
    val imageLocalPath: String? = null,
    val videoUrl: String? = null,
    val videoJobId: String? = null,
    val videoStatusLabel: String? = null,
    val citations: List<GroundingSource> = emptyList(),
    val modelId: String = "",
    val latencyMs: Long? = null,
    val isError: Boolean = false,
    val finishReason: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val lastModelId: String = "",
    val lastLatencyMs: Long? = null,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class AnalyticsRange(val label: String, val durationMillis: Long) {
    HOURS_24("24 hours", 24L * 60L * 60L * 1000L),
    DAYS_7("7 days", 7L * 24L * 60L * 60L * 1000L),
    DAYS_30("30 days", 30L * 24L * 60L * 60L * 1000L)
}

enum class RequestSource { CHAT, LAN_SERVER }

enum class RequestOutcome { SUCCESS, FAILED, STOPPED }

data class AnalyticsEvent(
    val id: Long = 0,
    val source: RequestSource = RequestSource.CHAT,
    val outcome: RequestOutcome,
    val retries: Int = 0,
    val latencyMs: Long,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class AnalyticsSnapshot(
    val range: AnalyticsRange,
    val totalRequests: Int,
    val successRatePercent: Int,
    val avgResponseSeconds: Double,
    val reportedTokens: Int,
    val chatCount: Int,
    val lanServerCount: Int,
    val failedCount: Int,
    val stoppedCount: Int,
    val retriesCount: Int,
    val inputTokens: Int,
    val outputTokens: Int,
    val reportedTokenRequests: Int,
    val activityBuckets: List<Int>,
    val startDateLabel: String
)

sealed interface StreamChunk {
    data class ThinkingDelta(val text: String) : StreamChunk
    data class ContentDelta(val text: String) : StreamChunk
    data class Citations(val sources: List<GroundingSource>) : StreamChunk
    data class UsageReport(val promptTokens: Int, val outputTokens: Int) : StreamChunk
    data class Finished(val reason: String?) : StreamChunk
}

sealed class AiError(val userMessage: String) : Exception(userMessage) {
    class InvalidKey(detail: String = "Invalid API key. Check your key in Providers.") : AiError(detail)
    class QuotaExceeded(detail: String = "Rate limit reached (HTTP 429). Please retry shortly.") : AiError(detail)
    class BillingRequired(detail: String = "This model or Search Grounding requires a paid billing-enabled API key.") : AiError(detail)
    class SafetyBlocked(val reason: String) : AiError("Blocked by safety filter ($reason). Edit your prompt and retry.")
    class NetworkFailure(detail: String) : AiError(detail)
}

data class ImageGenerationConfig(
    val resolution: String = "1K",
    val aspectRatio: String = "1:1",
    val thinkingLevel: ThinkingLevel = ThinkingLevel.MEDIUM,
    val referenceImageUris: List<String> = emptyList()
) {
    init {
        require(referenceImageUris.size <= 14) { "Nano Banana 2.1 supports up to 14 reference images." }
    }
}

data class VideoGenerationConfig(
    val durationSeconds: Int = 5,
    val aspectRatio: String = "16:9",
    val startKeyframeUri: String? = null,
    val endKeyframeUri: String? = null
) {
    val isKeyframeInterpolation: Boolean
        get() = startKeyframeUri != null && endKeyframeUri != null

    val maxAllowedSeconds: Int
        get() = if (isKeyframeInterpolation) 10 else 15

    fun validated(): VideoGenerationConfig {
        val clamped = durationSeconds.coerceIn(3, maxAllowedSeconds)
        return copy(durationSeconds = clamped)
    }
}

object Formatters {
    fun formatLatency(latencyMs: Long?): String {
        if (latencyMs == null) return "—"
        return if (latencyMs >= 1000L) {
            String.format(java.util.Locale.US, "%.2fs", latencyMs / 1000.0)
        } else {
            "${latencyMs} ms"
        }
    }

    fun formatTimestamp(millis: Long): String {
        val sdf = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(millis))
    }

    fun buildOpenAiEndpoint(baseUrl: String, pathSuffix: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        val suffix = pathSuffix.trimStart('/')
        return if (clean.endsWith("/v1")) "$clean/$suffix" else "$clean/v1/$suffix"
    }
}

package com.klokchat.api.data.repository

import com.klokchat.api.core.security.ApiKeyVault
import com.klokchat.api.data.remote.ChatCompletionRequest
import com.klokchat.api.data.remote.GeminiFilesApiClient
import com.klokchat.api.data.remote.GeminiNativeClient
import com.klokchat.api.data.remote.OpenAiCompatibleClient
import com.klokchat.api.domain.model.AiError
import com.klokchat.api.domain.model.AttachmentItem
import com.klokchat.api.domain.model.ChatMessage
import com.klokchat.api.domain.model.ProviderProfile
import com.klokchat.api.domain.model.ProviderType
import com.klokchat.api.domain.model.StreamChunk
import com.klokchat.api.domain.model.ThinkingLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Direct multi-provider router with transparent Files API streaming for attachments over 15 MB.
 * Requests go directly from the device to the selected provider using its Android Keystore key.
 */
class ChatRepository(
    private val keyVault: ApiKeyVault,
    private val geminiClient: GeminiNativeClient,
    private val openAiClient: OpenAiCompatibleClient,
    private val filesApiClient: GeminiFilesApiClient
) {
    fun streamReply(
        profile: ProviderProfile,
        modelId: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        attachments: List<AttachmentItem>,
        thinkingLevel: ThinkingLevel,
        enableSearchGrounding: Boolean
    ): Flow<StreamChunk> = flow {
        val key = keyVault.getPrimaryKey(profile.id)
            ?: throw AiError.InvalidKey("No API key saved for ${profile.name}. Open Providers to add one.")

        val client = when (profile.type) {
            ProviderType.GEMINI_NATIVE -> geminiClient
            ProviderType.OPENAI_COMPATIBLE -> openAiClient
        }

        val preparedAttachments = if (profile.type == ProviderType.GEMINI_NATIVE) {
            attachments.map { att ->
                if (att.requiresFilesApi && (att.uploadedFileUri == null || att.isRemoteUriExpired())) {
                    filesApiClient.uploadAttachment(profile.baseUrl, key.secret, att)
                } else {
                    att
                }
            }
        } else {
            attachments
        }

        val req = ChatCompletionRequest(
            baseUrl = profile.baseUrl,
            apiKey = key.secret,
            modelId = modelId,
            systemPrompt = systemPrompt,
            history = history,
            attachments = preparedAttachments,
            thinkingLevel = thinkingLevel,
            enableSearchGrounding = enableSearchGrounding
        )

        client.streamChat(req).collect { chunk ->
            emit(chunk)
        }
    }
}

package com.klokchat.api.ui.chat

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.klokchat.api.di.AppContainer
import com.klokchat.api.domain.model.AiError
import com.klokchat.api.domain.model.AnalyticsEvent
import com.klokchat.api.domain.model.AppMode
import com.klokchat.api.domain.model.AttachmentItem
import com.klokchat.api.domain.model.ChatMessage
import com.klokchat.api.domain.model.ChatSession
import com.klokchat.api.domain.model.ImageGenerationConfig
import com.klokchat.api.domain.model.MessageRole
import com.klokchat.api.domain.model.ModelCatalog
import com.klokchat.api.domain.model.ModelSpec
import com.klokchat.api.domain.model.ModelTier
import com.klokchat.api.domain.model.Persona
import com.klokchat.api.domain.model.ProviderProfile
import com.klokchat.api.domain.model.ProviderType
import com.klokchat.api.domain.model.RequestOutcome
import com.klokchat.api.domain.model.RequestSource
import com.klokchat.api.domain.model.StreamChunk
import com.klokchat.api.domain.model.ThinkingLevel
import com.klokchat.api.domain.model.VideoGenerationConfig
import com.klokchat.api.worker.VideoPollingWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatUiState(
    val sessions: List<ChatSession> = emptyList(),
    val activeSessionId: String = UUID.randomUUID().toString(),
    val messages: List<ChatMessage> = emptyList(),
    val profiles: List<ProviderProfile> = emptyList(),
    val activeProfile: ProviderProfile? = null,
    val models: List<ModelSpec> = ModelCatalog.defaults,
    val hasConfiguredKey: Boolean = false,
    val activeMode: AppMode = AppMode.CHAT,
    val selectedModel: ModelSpec = ModelCatalog.defaults.first(),
    val thinkingLevel: ThinkingLevel = ThinkingLevel.LOW,
    val enableSearchGrounding: Boolean = false,
    val personas: List<Persona> = emptyList(),
    val activePersona: Persona? = null,
    val pendingAttachments: List<AttachmentItem> = emptyList(),
    val imageConfig: ImageGenerationConfig = ImageGenerationConfig(),
    val videoConfig: VideoGenerationConfig = VideoGenerationConfig(),
    val composerText: String = "",
    val isStreaming: Boolean = false,
    val bannerMessage: String? = null,
    val searchQuery: String = "",
    val searchResults: List<Pair<String, String>> = emptyList()
)

class ChatViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var activeRequestStartNs: Long = 0L

    init {
        refreshWorkspace()
    }

    fun refreshWorkspace() {
        viewModelScope.launch {
            val profiles = container.database.getProfiles()
            val activeProfile = profiles.firstOrNull { it.isActive } ?: profiles.firstOrNull()
            val hasKeys = activeProfile?.let { container.keyVault.getKeyMetas(it.id).isNotEmpty() } ?: false
            val models = container.database.getModels()
            val personas = container.database.getPersonas()
            val sessions = container.database.getSessions()
            val currentSessionId = _uiState.value.activeSessionId
            val sessionId = if (sessions.any { it.id == currentSessionId }) {
                currentSessionId
            } else {
                sessions.firstOrNull()?.id ?: currentSessionId
            }
            val messages = container.database.getMessages(sessionId)

            val currentModel = _uiState.value.selectedModel
            val resolvedModel = models.firstOrNull { it.id == currentModel.id }
                ?: activeProfile?.let { prof -> models.firstOrNull { it.providerId == prof.id } }
                ?: models.firstOrNull()
                ?: ModelCatalog.defaults.first()

            _uiState.update {
                it.copy(
                    profiles = profiles,
                    activeProfile = activeProfile,
                    models = models,
                    selectedModel = resolvedModel,
                    hasConfiguredKey = hasKeys,
                    personas = personas,
                    activePersona = it.activePersona ?: personas.firstOrNull(),
                    sessions = sessions,
                    activeSessionId = sessionId,
                    messages = messages
                )
            }
        }
    }

    fun onComposerTextChanged(text: String) {
        _uiState.update { it.copy(composerText = text) }
    }

    fun selectMode(mode: AppMode) {
        val defaultModel = _uiState.value.models.firstOrNull { mode in it.supportedModes }
            ?: _uiState.value.selectedModel
        _uiState.update {
            it.copy(
                activeMode = mode,
                selectedModel = defaultModel,
                thinkingLevel = defaultModel.defaultThinking
            )
        }
    }

    fun selectModel(model: ModelSpec) {
        viewModelScope.launch {
            container.database.setActiveProfile(model.providerId)
            val profiles = container.database.getProfiles()
            val active = profiles.firstOrNull { it.isActive }
            val hasKey = active?.let { container.keyVault.getKeyMetas(it.id).isNotEmpty() } ?: false
            _uiState.update {
                it.copy(
                    profiles = profiles,
                    activeProfile = active,
                    hasConfiguredKey = hasKey,
                    selectedModel = model,
                    activeMode = model.supportedModes.firstOrNull() ?: AppMode.CHAT,
                    thinkingLevel = model.defaultThinking
                )
            }
        }
    }

    fun selectThinkingLevel(level: ThinkingLevel) {
        _uiState.update { it.copy(thinkingLevel = level) }
    }

    fun selectPersona(persona: Persona) {
        _uiState.update { it.copy(activePersona = persona) }
    }

    fun toggleSearchGrounding() {
        val profile = _uiState.value.activeProfile
        if (profile != null && !profile.hasPaidBilling) {
            _uiState.update { it.copy(bannerMessage = "Google Search Grounding requires a paid billing-enabled API key.") }
            return
        }
        _uiState.update { it.copy(enableSearchGrounding = !it.enableSearchGrounding) }
    }

    fun updateImageConfig(transform: (ImageGenerationConfig) -> ImageGenerationConfig) {
        _uiState.update { it.copy(imageConfig = transform(it.imageConfig)) }
    }

    fun updateVideoConfig(transform: (VideoGenerationConfig) -> VideoGenerationConfig) {
        _uiState.update { it.copy(videoConfig = transform(it.videoConfig).validated()) }
    }

    fun addAttachments(uris: List<Uri>) {
        viewModelScope.launch {
            val inspected = uris.map { container.prepareAttachment.inspect(it) }
            _uiState.update { it.copy(pendingAttachments = it.pendingAttachments + inspected) }
        }
    }

    fun removeAttachment(id: String) {
        _uiState.update { st -> st.copy(pendingAttachments = st.pendingAttachments.filterNot { it.id == id }) }
    }

    fun ingestSharedContent(sharedText: String?, sharedUris: List<Uri>) {
        if (!sharedText.isNullOrBlank()) {
            _uiState.update { it.copy(composerText = sharedText) }
        }
        if (sharedUris.isNotEmpty()) {
            addAttachments(sharedUris)
        }
    }

    fun startNewSession() {
        _uiState.update {
            it.copy(
                activeSessionId = UUID.randomUUID().toString(),
                messages = emptyList(),
                pendingAttachments = emptyList(),
                bannerMessage = null
            )
        }
    }

    fun openSession(sessionId: String) {
        viewModelScope.launch {
            val msgs = container.database.getMessages(sessionId)
            _uiState.update { it.copy(activeSessionId = sessionId, messages = msgs) }
        }
    }

    fun updateOfflineSearch(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        viewModelScope.launch {
            val results = container.database.searchOffline(query)
            _uiState.update { it.copy(searchResults = results) }
        }
    }

    fun stopStreaming() {
        val wasStreaming = _uiState.value.isStreaming
        activeJob?.cancel()
        activeJob = null
        _uiState.update { it.copy(isStreaming = false) }
        if (wasStreaming) {
            val elapsedMs = ((System.nanoTime() - activeRequestStartNs) / 1_000_000L).coerceAtLeast(1L)
            viewModelScope.launch {
                container.database.logAnalyticsEvent(
                    AnalyticsEvent(
                        source = RequestSource.CHAT,
                        outcome = RequestOutcome.STOPPED,
                        latencyMs = elapsedMs
                    )
                )
            }
        }
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(bannerMessage = message) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun sendPrompt() {
        val state = _uiState.value
        val prompt = state.composerText.trim()
        if (prompt.isBlank() && state.pendingAttachments.isEmpty()) return
        val profile = state.activeProfile ?: run {
            _uiState.update { it.copy(bannerMessage = "No provider profile configured.") }
            return
        }

        if (state.selectedModel.tier == ModelTier.PAID && !profile.hasPaidBilling && profile.type == ProviderType.GEMINI_NATIVE) {
            _uiState.update {
                it.copy(bannerMessage = "${state.selectedModel.displayName} requires Paid billing. Enable Paid tier in Settings or switch to a Free model.")
            }
            return
        }

        val sessionId = state.activeSessionId
        val modelId = state.selectedModel.id
        val userMsg = ChatMessage(
            sessionId = sessionId,
            role = MessageRole.USER,
            text = prompt,
            attachments = state.pendingAttachments,
            modelId = modelId
        )
        val updatedHistory = state.messages + userMsg

        _uiState.update {
            it.copy(
                messages = updatedHistory,
                composerText = "",
                pendingAttachments = emptyList(),
                isStreaming = true,
                bannerMessage = null
            )
        }

        activeRequestStartNs = System.nanoTime()
        activeJob = viewModelScope.launch {
            container.database.upsertSession(
                ChatSession(
                    id = sessionId,
                    title = prompt.take(42).ifBlank { "Attachment Chat" },
                    lastModelId = modelId
                )
            )
            container.database.saveMessage(userMsg)
            _uiState.update { it.copy(sessions = container.database.getSessions()) }

            when (state.activeMode) {
                AppMode.IMAGE -> runImageGeneration(profile, sessionId, prompt, state.imageConfig)
                AppMode.VIDEO -> runVideoGeneration(profile, sessionId, prompt, state.videoConfig)
                else -> runStreamingChat(profile, state, sessionId, prompt, updatedHistory, userMsg.attachments)
            }
        }
    }

    private suspend fun runStreamingChat(
        profile: ProviderProfile,
        state: ChatUiState,
        sessionId: String,
        promptTitle: String,
        history: List<ChatMessage>,
        attachments: List<AttachmentItem>
    ) {
        val assistantId = UUID.randomUUID().toString()
        val modelId = state.selectedModel.id
        val startNs = System.nanoTime()
        var reportedIn: Int? = null
        var reportedOut: Int? = null

        var draft = ChatMessage(
            id = assistantId,
            sessionId = sessionId,
            role = MessageRole.ASSISTANT,
            text = "",
            modelId = modelId
        )
        _uiState.update { it.copy(messages = it.messages + draft) }

        try {
            container.chatRepository.streamReply(
                profile = profile,
                modelId = modelId,
                systemPrompt = state.activePersona?.systemPrompt.orEmpty(),
                history = history,
                attachments = attachments,
                thinkingLevel = state.thinkingLevel,
                enableSearchGrounding = state.enableSearchGrounding
            ).collect { chunk ->
                draft = when (chunk) {
                    is StreamChunk.ContentDelta -> draft.copy(text = draft.text + chunk.text)
                    is StreamChunk.ThinkingDelta -> draft.copy(thinkingText = draft.thinkingText + chunk.text)
                    is StreamChunk.Citations -> draft.copy(citations = (draft.citations + chunk.sources).distinctBy { it.url })
                    is StreamChunk.Finished -> draft.copy(finishReason = chunk.reason)
                    is StreamChunk.UsageReport -> {
                        reportedIn = chunk.promptTokens
                        reportedOut = chunk.outputTokens
                        draft
                    }
                }
                replaceMessageInUi(draft)
            }

            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            draft = draft.copy(latencyMs = elapsedMs, isError = false)
            replaceMessageInUi(draft)
            container.database.saveMessage(draft)
            container.database.upsertSession(
                ChatSession(
                    id = sessionId,
                    title = promptTitle.take(42).ifBlank { "Chat" },
                    lastModelId = modelId,
                    lastLatencyMs = elapsedMs
                )
            )
            container.database.logAnalyticsEvent(
                AnalyticsEvent(
                    source = RequestSource.CHAT,
                    outcome = RequestOutcome.SUCCESS,
                    latencyMs = elapsedMs,
                    inputTokens = reportedIn,
                    outputTokens = reportedOut
                )
            )
            _uiState.update { it.copy(sessions = container.database.getSessions()) }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (err: Throwable) {
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val msg = (err as? AiError)?.userMessage ?: (err.message ?: "Request failed")
            draft = draft.copy(
                text = if (draft.text.isBlank()) msg else draft.text,
                latencyMs = elapsedMs,
                isError = true
            )
            replaceMessageInUi(draft)
            container.database.saveMessage(draft)
            container.database.logAnalyticsEvent(
                AnalyticsEvent(
                    source = RequestSource.CHAT,
                    outcome = RequestOutcome.FAILED,
                    latencyMs = elapsedMs
                )
            )
            _uiState.update { it.copy(bannerMessage = msg) }
        } finally {
            _uiState.update { it.copy(isStreaming = false) }
        }
    }

    private suspend fun runImageGeneration(
        profile: ProviderProfile,
        sessionId: String,
        prompt: String,
        config: ImageGenerationConfig
    ) {
        val startNs = System.nanoTime()
        try {
            val key = container.keyVault.getPrimaryKey(profile.id)?.secret
                ?: throw AiError.InvalidKey()
            val result = container.imageClient.generateImage(profile.baseUrl, key, prompt, config)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val msg = ChatMessage(
                sessionId = sessionId,
                role = MessageRole.ASSISTANT,
                text = result.captionText,
                imageLocalPath = result.localFilePath,
                modelId = "gemini-nano-banana-2.1",
                latencyMs = elapsedMs
            )
            container.database.saveMessage(msg)
            container.database.logAnalyticsEvent(
                AnalyticsEvent(source = RequestSource.CHAT, outcome = RequestOutcome.SUCCESS, latencyMs = elapsedMs)
            )
            _uiState.update { it.copy(messages = it.messages + msg) }
        } catch (err: Throwable) {
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            container.database.logAnalyticsEvent(
                AnalyticsEvent(source = RequestSource.CHAT, outcome = RequestOutcome.FAILED, latencyMs = elapsedMs)
            )
            _uiState.update { it.copy(bannerMessage = err.message ?: "Image generation failed") }
        } finally {
            _uiState.update { it.copy(isStreaming = false) }
        }
    }

    private suspend fun runVideoGeneration(
        profile: ProviderProfile,
        sessionId: String,
        prompt: String,
        config: VideoGenerationConfig
    ) {
        val startNs = System.nanoTime()
        try {
            val key = container.keyVault.getPrimaryKey(profile.id)?.secret
                ?: throw AiError.InvalidKey()
            val job = container.videoClient.startVideoGeneration(profile.baseUrl, key, prompt, config)
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val videoMsg = ChatMessage(
                sessionId = sessionId,
                role = MessageRole.ASSISTANT,
                text = "Video prompt: $prompt (${config.validated().durationSeconds}s)",
                videoJobId = job.interactionId,
                videoStatusLabel = "Queued (${job.status})...",
                modelId = "gemini-omni-1.2-flash",
                latencyMs = elapsedMs
            )
            container.database.saveMessage(videoMsg)
            container.database.logAnalyticsEvent(
                AnalyticsEvent(source = RequestSource.CHAT, outcome = RequestOutcome.SUCCESS, latencyMs = elapsedMs)
            )
            _uiState.update { it.copy(messages = it.messages + videoMsg, isStreaming = false) }

            val workReq = OneTimeWorkRequestBuilder<VideoPollingWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(VideoPollingWorker.KEY_BASE_URL, profile.baseUrl)
                        .putString(VideoPollingWorker.KEY_PROFILE_ID, profile.id)
                        .putString(VideoPollingWorker.KEY_INTERACTION_ID, job.interactionId)
                        .build()
                ).build()
            val wm = WorkManager.getInstance(appContext)
            wm.enqueue(workReq)
            wm.getWorkInfoByIdFlow(workReq.id).collect { info ->
                if (info == null) return@collect
                when (info.state) {
                    WorkInfo.State.RUNNING -> {
                        val label = info.progress.getString(VideoPollingWorker.KEY_STATUS) ?: "Rendering..."
                        replaceMessageInUi(videoMsg.copy(videoStatusLabel = label))
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        val uri = info.outputData.getString(VideoPollingWorker.KEY_VIDEO_URI)
                        val done = videoMsg.copy(videoUrl = uri, videoStatusLabel = "Ready")
                        container.database.saveMessage(done)
                        replaceMessageInUi(done)
                    }
                    WorkInfo.State.FAILED -> {
                        val err = info.outputData.getString(VideoPollingWorker.KEY_ERROR) ?: "Failed"
                        val failed = videoMsg.copy(videoStatusLabel = "Error: $err", isError = true)
                        replaceMessageInUi(failed)
                    }
                    else -> Unit
                }
            }
        } catch (err: Throwable) {
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            container.database.logAnalyticsEvent(
                AnalyticsEvent(source = RequestSource.CHAT, outcome = RequestOutcome.FAILED, latencyMs = elapsedMs)
            )
            _uiState.update { it.copy(bannerMessage = err.message ?: "Video generation failed", isStreaming = false) }
        }
    }

    fun saveImageToGallery(localPath: String) {
        viewModelScope.launch {
            val ok = container.mediaStoreSaver.saveImageToGallery(localPath, "KLOK_CHAT_${System.currentTimeMillis()}.png")
            _uiState.update { it.copy(bannerMessage = if (ok) "Image saved to Gallery/KLOK CHAT" else "Could not save image") }
        }
    }

    fun saveVideoToGallery(videoUrl: String) {
        viewModelScope.launch {
            val ok = container.mediaStoreSaver.saveVideoUrlToGallery(videoUrl, "KLOK_CHAT_${System.currentTimeMillis()}.mp4")
            _uiState.update { it.copy(bannerMessage = if (ok) "Video saved to Movies/KLOK CHAT" else "Could not save video") }
        }
    }

    private fun replaceMessageInUi(updated: ChatMessage) {
        _uiState.update { st ->
            st.copy(messages = st.messages.map { if (it.id == updated.id) updated else it })
        }
    }
}

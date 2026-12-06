package com.klokchat.api.di

import android.content.Context
import com.klokchat.api.core.media.MediaStoreSaver
import com.klokchat.api.core.security.ApiKeyVault
import com.klokchat.api.core.security.AppPreferencesStore
import com.klokchat.api.core.security.TinkCryptoManager
import com.klokchat.api.data.local.LocalDatabase
import com.klokchat.api.data.remote.GeminiFilesApiClient
import com.klokchat.api.data.remote.GeminiNativeClient
import com.klokchat.api.data.remote.ImageStudioClient
import com.klokchat.api.data.remote.LiveWebSocketClient
import com.klokchat.api.data.remote.ModelProbeClient
import com.klokchat.api.data.remote.OpenAiCompatibleClient
import com.klokchat.api.data.remote.VideoInteractionsClient
import com.klokchat.api.data.repository.ChatRepository
import com.klokchat.api.domain.usecase.PrepareAttachmentUseCase
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(appContext: Context) {

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    val cryptoManager = TinkCryptoManager(appContext)
    val keyVault = ApiKeyVault(appContext, cryptoManager, json)
    val preferences = AppPreferencesStore(appContext)
    val database = LocalDatabase(appContext)

    val geminiClient = GeminiNativeClient(appContext, httpClient, json)
    val openAiClient = OpenAiCompatibleClient(httpClient, json)
    val filesApiClient = GeminiFilesApiClient(appContext, httpClient, json)
    val imageClient = ImageStudioClient(appContext, httpClient, json)
    val videoClient = VideoInteractionsClient(httpClient, json)
    val liveClient = LiveWebSocketClient(httpClient, json)
    val modelProbeClient = ModelProbeClient(httpClient)

    val prepareAttachment = PrepareAttachmentUseCase(appContext)
    val mediaStoreSaver = MediaStoreSaver(appContext)

    val chatRepository = ChatRepository(
        keyVault = keyVault,
        geminiClient = geminiClient,
        openAiClient = openAiClient,
        filesApiClient = filesApiClient
    )
}

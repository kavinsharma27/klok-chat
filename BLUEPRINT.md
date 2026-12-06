# KLOK CHAT API — Technical Blueprint

## 1. Android Project File Blueprint (`android/`)

```text
android/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── drawable-nodpi/ (klok_chat_logo.png, klok_chat_mark.png)
        │   │   ├── mipmap-{mdpi..xxxhdpi}/ (ic_launcher_foreground.png)
        │   │   ├── mipmap-anydpi-v26/ (ic_launcher.xml, ic_launcher_round.xml)
        │   │   ├── values/ (colors.xml, strings.xml, themes.xml)
        │   │   └── xml/ (backup_rules.xml, data_extraction_rules.xml)
        │   └── java/com/klokchat/api/
        │       ├── KlokChatApplication.kt
        │       ├── MainActivity.kt
        │       ├── di/AppContainer.kt
        │       ├── domain/
        │       │   ├── model/Models.kt
        │       │   └── usecase/PrepareAttachmentUseCase.kt
        │       ├── core/
        │       │   ├── audio/LiveAudioEngine.kt
        │       │   ├── export/ProjectZipExporter.kt
        │       │   ├── media/MediaStoreSaver.kt
        │       │   └── security/
        │       │       ├── ApiKeyVault.kt
        │       │       ├── AppPreferencesStore.kt
        │       │       └── TinkCryptoManager.kt
        │       ├── data/
        │       │   ├── local/LocalDatabase.kt
        │       │   ├── remote/
        │       │   │   ├── AiClients.kt
        │       │   │   ├── GeminiFilesApiClient.kt
        │       │   │   ├── LiveWebSocketClient.kt
        │       │   │   ├── MediaStudioClients.kt
        │       │   │   └── ModelProbeClient.kt
        │       │   └── repository/ChatRepository.kt
        │       ├── worker/VideoPollingWorker.kt
        │       └── ui/
        │           ├── theme/Theme.kt
        │           ├── components/
        │           │   ├── AppChrome.kt
        │           │   ├── CodeAndSandbox.kt
        │           │   ├── MediaAndDialogs.kt
        │           │   └── ProviderWebIcon.kt
        │           ├── chat/
        │           │   ├── ChatScreen.kt
        │           │   └── ChatViewModel.kt
        │           ├── live/LiveSessionScreen.kt
        │           └── settings/
        │               ├── AnalyticsScreen.kt
        │               ├── ModelsScreen.kt
        │               ├── MoreScreen.kt
        │               └── SettingsScreens.kt
        └── test/java/com/klokchat/api/
            └── ApiGuardsTest.kt
```

---

## 2. Navigation Graph Blueprint

| Route | Screen | Entry Points |
| :--- | :--- | :--- |
| `chat` | `ChatScreen` | Start destination, Bottom Nav `Chat` |
| `models` | `ModelsScreen` | Bottom Nav `Models`, Drawer, Settings Home, Model Sheet |
| `analytics` | `AnalyticsScreen` | Bottom Nav `Analytics`, Drawer, Settings Home |
| `settings` | `SettingsHomeScreen` | Bottom Nav `Settings`, Top App Bar `Settings`, Drawer |
| `providers` | `ProvidersScreen` | Settings Home, Drawer, Welcome Hero |
| `add_provider?presetId={id}` | `AddProviderScreen` | Providers row (`add key`), `Add custom endpoint`, Settings Home |
| `more` | `MoreScreen` | Settings Home, Drawer |
| `personas` | `PersonaManagerScreen` | Settings Home, Drawer |
| `live` | `LiveSessionScreen` | Mode Chip `Live` |

---

## 3. Provider Preset Matrix

| ID | Display Name | Protocol | Default Base URL | Default Model | Web Icon Slug |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `google` | Google AI Studio | `GEMINI_NATIVE` | `https://generativelanguage.googleapis.com` | `gemini-4-hydrogen` | `gemini-color` |
| `openai` | ChatGPT (OpenAI) | `OPENAI_COMPATIBLE` | `https://api.openai.com/v1` | `gpt-4.1-mini` | `openai` |
| `anthropic` | Claude (Anthropic) | `OPENAI_COMPATIBLE` | `https://api.anthropic.com/v1` | `claude-sonnet-4` | `claude-color` |
| `deepseek` | DeepSeek | `OPENAI_COMPATIBLE` | `https://api.deepseek.com/v1` | `deepseek-chat` | `deepseek-color` |
| `mistral` | Mistral | `OPENAI_COMPATIBLE` | `https://api.mistral.ai/v1` | `mistral-large-latest` | `mistral-color` |
| `nvidia` | Nvidia (NIM) | `OPENAI_COMPATIBLE` | `https://integrate.api.nvidia.com/v1` | `meta/llama-3.3-70b-instruct` | `nvidia-color` |
| `openrouter` | OpenRouter | `OPENAI_COMPATIBLE` | `https://openrouter.ai/api/v1` | `openai/gpt-4o-mini` | `openrouter` |
| `qwen` | Qwen (Alibaba) | `OPENAI_COMPATIBLE` | `https://dashscope-intl.aliyuncs.com/compatible-mode/v1` | `qwen-plus` | `qwen-color` |
| `zai` | Z.ai (GLM) | `OPENAI_COMPATIBLE` | `https://api.z.ai/api/paas/v4/v1` | `glm-4.5` | `zai` (fallback: `zhipu-color`) |

---

## 4. API & Guardrail Contracts

- **Gemini Streaming:** `POST {baseUrl}/v1beta/models/{modelId}:streamGenerateContent?alt=sse` with `x-goog-api-key`, `thinkingConfig`, and optional `googleSearch` tool (paid billing gated).
- **OpenAI-Compatible Streaming:** `POST {baseUrl}/chat/completions` (normalized to ensure a single `/v1` segment) with `Authorization: Bearer {key}`, `"stream": true`, and `"stream_options": { "include_usage": true }`.
- **Model Health Probe:** `ModelProbeClient.probeModel()` sends a minimal 4-token ping and measures `System.nanoTime()` round-trip latency, logging success/failure to `request_analytics`.
- **Image Studio (`gemini-nano-banana-2.1`):** Omits unsupported sampling params (`temperature`, `topP`, `topK`, `seed`, `logprobs`); enforces `<= 14` reference images.
- **Video Studio (`gemini-omni-1.2-flash`):** Uses `/v1beta/interactions` with `"delivery": "uri"` and clamps duration to `3–10s` when start+end keyframes are set (`3–15s` standard).

---

## 5. Verification & Unit Tests (`ApiGuardsTest.kt`)

- API key masking hides middle secret characters (`AIza••••ABCD`).
- OpenAI `/v1` URL normalization prevents duplicate `/v1/v1` paths.
- All 9 official provider presets are registered.
- Video duration clamping (`10s` keyframe cap vs `15s` standard).
- Image reference cap rejects `> 14` reference URIs.
- Analytics snapshot calculation excludes `STOPPED` requests from `successRatePercent`.
- Multi-block Markdown code extraction detects file headers for ZIP export.

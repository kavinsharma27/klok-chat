# KLOK CHAT API — System Architecture

KLOK CHAT API uses a clean, modular **MVVM + Repository** architecture designed for privacy-first BYOK execution on Android (`minSdk 26`, `compileSdk 36`).

---

## Layered Architecture Diagram

```text
┌─────────────────────────────────────────────────────────────────────────┐
│ 1. PRESENTATION LAYER (Jetpack Compose + Material 3)                    │
│  • MainActivity.kt (NavHost + Edge-to-Edge + Share Sheet Intake)        │
│  • ChatScreen.kt + ChatViewModel.kt (Per-Message Time/Model/Latency)    │
│  • CodeAndSandbox.kt (Clipboard Copy + Sandboxed WebView Preview)       │
│  • ProviderWebIcon.kt (Coil 3 SVG Multi-CDN Official Provider Logos)    │
│  • SettingsScreens.kt (Settings Home, Providers, Add Provider, Personas)│
│  • ModelsScreen.kt (Per-Model Probe Test + Edit/Remove Mode)            │
│  • AnalyticsScreen.kt (24h/7d/30d KPIs, Activity Bars, Usage Details)   │
│  • MoreScreen.kt (Developer: Kavin Sharma, Recovery, Full Device Wipe)  │
│  • LiveSessionScreen.kt (Bidirectional Voice + Live Translate UI)       │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ StateFlow / Coroutines
┌───────────────────────────────▼─────────────────────────────────────────┐
│ 2. DOMAIN & SECURITY LAYER                                              │
│  • Models.kt (9 Provider Presets, ModelSpec, AnalyticsSnapshot, Errors) │
│  • PrepareAttachmentUseCase.kt (Size, PDF Page Count, Token Estimator)  │
│  • TinkCryptoManager.kt (Android Keystore + Google Tink AES256-GCM)     │
│  • ApiKeyVault.kt (Off-Main-Thread DataStore Encrypted Key Vault)       │
│  • AppPreferencesStore.kt (Theme, Dynamic Color, Watermark Opacity)     │
│  • LiveAudioEngine.kt (16kHz AudioRecord + AEC / 24kHz AudioTrack)      │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ Direct Device-to-Provider Routing
┌───────────────────────────────▼─────────────────────────────────────────┐
│ 3. LOCAL PERSISTENCE & BACKGROUND WORK                                  │
│  • LocalDatabase.kt (SQLiteOpenHelper v3)                               │
│      ├── sessions (title, last_model_id, last_latency_ms, updated_at)   │
│      ├── messages (text, thinking, model_id, latency_ms, is_error)      │
│      ├── messages_search (indexed table, offline LIKE search)            │
│      ├── provider_profiles (9 Seeded Presets + Custom /v1 Endpoints)    │
│      ├── models (Editable Model Catalog)                                │
│      ├── personas (System Prompt Presets)                               │
│      └── request_analytics (Retains <= 30 days / <= 10,000 rows)        │
│  • VideoPollingWorker.kt (WorkManager 5s Interactions Polling)          │
│  • MediaStoreSaver.kt & ProjectZipExporter.kt                           │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ OkHttp 5.2.1 (SSE, Resumable, WSS)
┌───────────────────────────────▼─────────────────────────────────────────┐
│ 4. REMOTE PROVIDER CLIENTS (Zero Intermediary Server)                   │
│  • GeminiNativeClient.kt (v1beta SSE + Search Grounding + Thoughts)     │
│  • OpenAiCompatibleClient.kt (/v1/chat/completions SSE + stream usage)  │
│  • ModelProbeClient.kt (Lightweight Endpoint Health & Latency Timer)    │
│  • GeminiFilesApiClient.kt (Streaming Resumable Upload >15 MB, 48h TTL) │
│  • MediaStudioClients.kt (Nano Banana 2.1 Image + Omni 1.2 Flash Video) │
│  • LiveWebSocketClient.kt (BidiGenerateContent WSS + Resumption Handle) │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## Core Architectural Decisions

1. **Zero Backend Proxy (Direct BYOK):** Every network call goes straight from the user's device to the configured provider endpoint. Keys are encrypted via Tink `AEAD` (`AES256-GCM`) with Android Keystore master keys and excluded from Android Auto Backup (`backup_rules.xml`, `data_extraction_rules.xml`).
2. **Privacy-Preserving Analytics:** The `request_analytics` table stores only `source`, `outcome`, `retries`, `latency_ms`, `input_tokens`, `output_tokens`, and `timestamp`. No prompts, replies, or API keys are ever written to analytics. Stopped requests are tracked separately and excluded from the success rate denominator.
3. **Memory-Safe Media Handling:** Attachments over `15 MB` bypass Base64 inlining and stream directly from `ContentResolver` to the Gemini Files API (`GeminiFilesApiClient.kt`). Generated videos use Interactions API `"delivery": "uri"` and play via Media3 `ExoPlayer` to prevent Android heap OOM crashes.
4. **Strict WebView Sandboxing:** Live HTML previews run inside `WebPreviewSandboxDialog` with `allowFileAccess = false`, `allowContentAccess = false`, `domStorageEnabled = false`, and `shouldOverrideUrlLoading` returning `true` to block external navigation.
5. **Single-Key Deterministic Routing:** Requests execute directly against the selected provider's active key without silent HTTP 429 rotation, surfacing clear status errors and logging latency transparently to both the message footer and Analytics.

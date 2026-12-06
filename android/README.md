# KLOK CHAT API — Android App (v4)

**Developer:** Kavin Sharma  
**Package:** `com.klokchat.api`  
**Stack:** Kotlin 2.3 • Jetpack Compose (Material 3) • OkHttp 5.2 • Jetpack DataStore + Google Tink (AES256-GCM) • SQLite FTS5 • Coil 3 SVG • Media3 ExoPlayer • WorkManager

## Features Included
- **9 Official AI Providers with Web Icons:** Google AI Studio, ChatGPT (OpenAI), Claude (Anthropic), DeepSeek, Mistral, Nvidia (NIM), OpenRouter, Qwen (Alibaba), and Z.ai (GLM), plus custom `/v1` OpenAI-compatible endpoints.
- **Providers & Add Provider Screens:** Preset picker, `/v1` Base URL validation, show/hide API key toggle, and hardware-backed Android Keystore encryption (excluded from cloud backup).
- **Models Screen (Test + Latency + Edit/Remove):** Test individual models or all models with live HTTP health checks reporting Success/Error + measured latency, add custom model IDs, and toggle **Edit** mode to remove models.
- **On-Device Analytics Screen:** `24 hours`, `7 days`, and `30 days` views with 2×2 KPI cards (`Requests`, `Success rate`, `Avg. response`, `Reported tokens`), green `REQUEST ACTIVITY` bar chart, and `USAGE DETAILS` breakdown (retained locally up to 30 days / 10,000 requests; zero prompts, replies, or keys recorded).
- **Per-Chat Metadata Footer:** Every AI message displays its **time**, **model ID**, and **latency** directly underneath, and recent chats in the drawer show time, model, and latency.
- **Code Output Copy to Clipboard & Live HTML Sandbox:** Every fenced code block includes a one-tap **Copy** button (with visual confirmation + Toast), offline sandboxed HTML **Preview**, and multi-file **ZIP** export.
- **More, Recovery & About:** License redemption, feedback, collapsible **About** crediting **Kavin Sharma**, and full **Delete account and data** device wipe.
- **Clean Focused Workspace:** Search grounding, Chat/Code/Image/Video/Live modes, calibrated background app logo watermark with opacity slider, and OLED Dark / Light theme toggle.

## How to Open & Build
1. Extract `KLOK-CHAT-Android-App-v4.zip`.
2. Open the `KLOK-CHAT-Android-App-v4` folder in **Android Studio**.
3. Let Gradle sync (JDK 17, `compileSdk 36`, `minSdk 26`).
4. Run on an Android device or emulator, or run `./gradlew testDebugUnitTest` to execute the unit tests.

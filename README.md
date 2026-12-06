# KLOK CHAT API

**Developer:** Kavin Sharma  
**Repository:** `https://github.com/kavinsharma27/klok-chat.git`  
**Package:** `com.klokchat.api`  

KLOK CHAT API is an open-source, self-contained Bring-Your-Own-Key (BYOK) Android AI client built with Kotlin and Jetpack Compose (Material 3). API keys stay exclusively inside the device's hardware-backed Android Keystore (via Jetpack DataStore + Google Tink AES256-GCM), and all requests go directly from the device to your configured AI providers.

---

## Repository Contents

| Path | Description |
| :--- | :--- |
| `PROMPT.md` | Master build & specification prompt for KLOK CHAT API |
| `ARCHITECTURE.md` | MVVM, security, on-device search, analytics, and OkHttp networking architecture |
| `BLUEPRINT.md` | Complete project tree, screen navigation map, data models, and API contracts |
| `docs/index.html` | Interactive Front + Back Android UI web preview (GitHub Pages ready) |
| `AGENTS.md` | Open-standard guide for AI coding agents working on this repository |
| `.agents/skills/` | Modular development skills for Compose features, provider connectors, and UI sync |
| `android/` | Complete Android Studio Kotlin + Jetpack Compose project (`compileSdk 36`, `minSdk 26`) |
| `.github/workflows/android-ci.yml` | GitHub Actions workflow to run JVM unit tests on push/PR |

---

## Key Features

- **9 Built-In Providers with Official Web Icons:** Google AI Studio, ChatGPT (OpenAI), Claude (Anthropic), DeepSeek, Mistral, Nvidia (NIM), OpenRouter, Qwen (Alibaba), and Z.ai (GLM), plus custom `/v1` OpenAI-compatible endpoints.
- **Hardware-Backed Key Vault:** Jetpack DataStore + Google Tink (`AES256-GCM`) backed by Android Keystore, explicitly excluded from Android cloud backup and device transfer.
- **Models Screen (Test + Latency + Edit/Remove):** Live HTTP probe per model (or test all) reporting `Success` / `Error` and exact latency (`ms`/`s`), `+ Add` custom models, and `Edit` mode to remove models.
- **On-Device Analytics (`24 hours` / `7 days` / `30 days`):** Tracks requests, success rate, average response time, reported tokens, green `REQUEST ACTIVITY` bar chart, and `USAGE DETAILS` for up to 30 days or 10,000 requests—without recording prompts, replies, or keys.
- **Per-Chat Metadata Footer:** Displays **time**, **model ID**, and **response latency** beneath every AI reply and on recent chats in the drawer.
- **Code Output Copy to Clipboard & HTML Sandbox:** Every fenced code block provides a one-tap **Copy** button (`ClipboardManager` + Toast), offline sandboxed HTML **Preview**, and multi-file **ZIP** export.
- **Multimodal Workspace:** Chat, Code, 4K Image Studio (`1K`/`2K`/`4K`, up to 14 reference images), Video Studio (Interactions API + WorkManager polling + Media3 ExoPlayer), Live Voice / Translate WebSocket, and Google Search Grounding.
- **More, Recovery & Device Wipe:** License key redemption, feedback dialog, collapsible **About** crediting **Kavin Sharma**, and one-tap **Delete account and data**.

---

## Interactive Web UI Preview (GitHub Pages)

Enable GitHub Pages in **Settings → Pages → Source: Deploy from a branch → Branch: `main` → Folder: `/docs`** to serve `docs/index.html` live at:

`https://kavinsharma27.github.io/klok-chat/`

---

## Building the Android App

1. Open the `android/` directory in **Android Studio** (JDK 17, `compileSdk 36`, `minSdk 26`).
2. Let Gradle sync using the bundled version catalog (`android/gradle/libs.versions.toml`).
3. Run on a physical Android device or emulator, or run unit tests via:
   ```bash
   cd android
   ./gradlew testDebugUnitTest
   ```

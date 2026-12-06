# KLOK CHAT API — Master Build Prompt

Use this prompt to regenerate, extend, or audit the **KLOK CHAT API** Android application (`com.klokchat.api`) and its synchronized interactive HTML UI preview.

---

## Product Vision & Identity
- **App Name:** KLOK CHAT API (`KLOK CHAT`)
- **Developer:** Kavin Sharma (`https://github.com/kavinsharma27/klok-chat.git`)
- **Platform:** Android (Kotlin 2.3+, Jetpack Compose + Material 3, `minSdk 26`, `targetSdk 35`, `compileSdk 36`)
- **Theme:** OLED Navy Dark default (`#0B1220` background, `#33C9FF` cyan primary, `#16C47F` analytics green) with Clean Light mode toggle, optional Material You Dynamic Color, and a subtle calibrated background app logo watermark with adjustable opacity (`3%`–`18%`).

---

## Core Functional Requirements

### 1. Workspace & Chat Experience
- **Modes:** `Chat`, `Code`, `Image`, `Video`, and `Live` (plus `Search` grounding toggle when Paid billing is enabled).
- **Explicit Exclusions:** Do **not** include Google Maps grounding, Deep Research, or Auto-Rotate on HTTP 429.
- **Per-Chat Metadata:** Under every AI response, render compact pills displaying **time**, **model ID**, and **latency** (green for success, red for errors). Show time, model ID, and latency on recent chat items in the slide-out drawer.
- **Code Output Actions:** Parse fenced Markdown code blocks into dedicated cards with:
  - One-tap **Copy to Clipboard** button (`ClipboardManager` + checkmark state + Toast/banner feedback).
  - Offline sandboxed HTML/SVG **Preview** (`WebView` with `allowFileAccess=false`, `allowContentAccess=false`, external URL navigation blocked).
  - Multi-file **Export ZIP** action when 2+ code blocks appear in a reply.
- **Attachments:** Pre-upload inspector showing file size, PDF page count, estimated tokens, and automatic routing (`<= 15 MB` inline base64; `> 15 MB` streamed via Gemini Files API resumable upload with 48h TTL).
- **Offline FTS5 Search:** Instant full-text search over local chat history inside the navigation drawer.

### 2. Providers & Security
- **9 Official Presets with Original Web Icons:**
  1. Google AI Studio (`GEMINI_NATIVE`)
  2. ChatGPT (OpenAI) (`/v1`)
  3. Claude (Anthropic) (`/v1`)
  4. DeepSeek (`/v1`)
  5. Mistral (`/v1`)
  6. Nvidia (NIM) (`/v1`)
  7. OpenRouter (`/v1`)
  8. Qwen (Alibaba) (`/v1`)
  9. Z.ai (GLM) (`/v1`)
- Load original provider SVG icons from the web (`@lobehub/icons-static-svg` across multiple CDNs, falling back to official domain favicons and a clean monogram badge).
- **Add Provider Screen:** Preset selector, Label, Base URL (enforcing `/v1` suffix for OpenAI-compatible/custom endpoints), and masked API key input with show/hide toggle.
- **Encryption:** Encrypt all keys off the main thread using **Jetpack DataStore + Google Tink (`AES256-GCM`)** with an Android Keystore master key, excluded from cloud backup and device transfer.

### 3. Models Management & Latency Testing
- List all configured models with their provider's web icon, display name, model ID, and `FREE`/`PAID` badge.
- Provide a **Test** button per model (plus **Test all** and **+ Add**) that sends a lightweight live probe to the endpoint and renders a green **Success** or red **Error** result banner with measured latency.
- Provide an **Edit** button in the top bar that toggles rows into red **Remove** buttons (with a **Restore Default Models** button if the list is emptied).

### 4. On-Device Analytics
- Privacy notice: *"Chat and LAN server usage on this device. Up to 30 days or 10,000 requests. No prompts, replies or keys are recorded here."*
- Timeframe filter pills: `24 hours`, `7 days`, `30 days`, plus top-bar refresh button.
- 2×2 KPI cards: `Requests`, `Success rate`, `Avg. response`, `Reported tokens`.
- Green 7-bucket `REQUEST ACTIVITY` bar chart with date axis.
- `USAGE DETAILS` rows: `Chat`, `LAN server`, `Failed requests`, `Stopped`, `Retries`, `Input tokens`, `Output tokens`, and reporting footnote (*stopped requests do not affect success rate*).

### 5. Settings, Personas & More
- **Settings Home:** Brand header, quick links to Providers, Models, Analytics, Personas, and More; toggles for Paid Billing, OLED Dark Theme, Material You Dynamic Color, and Background Logo Opacity slider.
- **More Screen:** Purchase & Recovery (`Restore purchases`, `Redeem a license key`, `Lost your license key?`), Help & About (`Send feedback`, collapsible `About` crediting **Developer: Kavin Sharma**), and Device Data (`Delete account and data` with confirmation wiping Keystore keys, SQLite DB, analytics, and preferences).

### 6. Multimodal Studios
- **Image Studio (`gemini-nano-banana-2.1`):** `1K`/`2K`/`4K`, aspect ratios (`1:1`, `16:9`, `9:16`, `9:20`), up to 14 reference images, MediaStore gallery export. Omit unsupported `temperature`, `topP`, `topK`, `seed`, and `logprobs`.
- **Video Studio (`gemini-omni-1.2-flash`):** Interactions API with `"delivery": "uri"`, `3–15s` standard duration (`3–10s` cap when keyframe interpolation is enabled), WorkManager 5s polling, and Media3 ExoPlayer playback.
- **Live Voice (`gemini-4-live` / `gemini-4-live-translate`):** Bidirectional WebSocket with 16 kHz AudioRecord + AEC, 24 kHz AudioTrack playback, and session resumption handle.

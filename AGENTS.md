# AGENTS.md — KLOK CHAT API

Guide for AI coding agents working in `https://github.com/kavinsharma27/klok-chat.git`.

## Project Overview
KLOK CHAT API (`com.klokchat.api`, developed by Kavin Sharma) is a Kotlin + Jetpack Compose BYOK Android AI client (`android/`) paired with an interactive browser UI preview (`docs/index.html`).

## Setup & Verification Commands
Run Gradle commands from the `android/` directory using JDK 17:
- Run unit tests: `cd android && ./gradlew testDebugUnitTest`
- Build debug APK: `cd android && ./gradlew assembleDebug`
- Lint check: `cd android && ./gradlew lintDebug`

## Non-Negotiable Architecture & Security Rules
1. **Never log or persist plaintext API keys** in SQLite, Logcat, or analytics tables. All secrets must go through `ApiKeyVault` (Jetpack DataStore + Google Tink `AES256-GCM` + Android Keystore).
2. **Keep `backup_rules.xml` and `data_extraction_rules.xml` excluding** `klokchat_key_vault.preferences_pb` and `klokchat_tink_keyset_prefs.xml`.
3. **Privacy-first Analytics:** `request_analytics` must store counts, outcomes, retries, latency, and token totals only—never prompts, replies, or keys. Retain at most 30 days or 10,000 rows.
4. **Preserve explicit feature exclusions:** Do not re-introduce Google Maps grounding, Deep Research, or Auto-Rotate on HTTP 429 unless explicitly requested.
5. **Preserve required UI features:**
   - Official web provider SVG icons (`ProviderWebIcon.kt` via Coil 3 SVG).
   - Per-message footer beneath every AI reply showing **time**, **model ID**, and **latency**.
   - Code output cards (`CodeBlockCard`) with one-tap **Copy to Clipboard** (`ClipboardManager`) and sandboxed HTML preview.
   - `ModelsScreen.kt` with per-model **Test** (Success/Error + latency) and **Edit** mode to remove models.
   - `MoreScreen.kt` About section crediting **Developer: Kavin Sharma**.
6. **Keep Web UI in Sync:** When changing screens, navigation, or payload contracts in `android/`, mirror the visual and payload updates in `docs/index.html` so GitHub Pages stays accurate.

7. **SQLite portability:** Android's bundled SQLite does not guarantee the optional FTS5 module, so offline search uses the ordinary indexed `messages_search` table with `LIKE`. Do not re-introduce `CREATE VIRTUAL TABLE ... USING fts5` — it crashes on first launch.
8. **Keyboard-safe forms:** Screens with text inputs must apply `imePadding()` so their primary button stays reachable while the soft keyboard is open.

## Modular Project Skills
Load the relevant skill under `.agents/skills/` before making focused changes:
- `.agents/skills/klok-android-feature/SKILL.md` — Adding Compose screens, ViewModel state, SQLite schema migrations, and unit tests.
- `.agents/skills/klok-provider-connector/SKILL.md` — Adding BYOK AI providers, `/v1` URL validation, official web SVG icons, and latency probing.
- `.agents/skills/klok-ui-web-sync/SKILL.md` — Syncing `docs/index.html` with Android Compose screens and verifying GitHub Pages output.

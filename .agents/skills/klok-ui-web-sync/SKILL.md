---
name: klok-ui-web-sync
description: Keep the standalone interactive HTML UI reference (docs/index.html) synchronized with the KLOK CHAT Android Jetpack Compose screens and backend payload contracts.
---

# Skill: KLOK CHAT Web UI Reference Sync

## When to Use
Use this skill whenever the Android UI (`android/`) or API payloads change, so `docs/index.html` (served on GitHub Pages) remains an accurate Front + Back interactive simulator.

## Checklist
1. **Visual Parity:** Ensure `docs/index.html` mirrors all active tabs (`Chat`, `Models`, `Analytics`, `Settings`), subpages (`Providers`, `Add provider`, `More`), OLED Dark/Light themes, and watermark opacity control.
2. **Provider Icons:** Keep `PROVIDER_ICON_META` slugs and domain fallbacks aligned with `ProviderPresetCatalog` in `Models.kt`.
3. **Interactive Behaviors:**
   - Code blocks must include the one-tap **Copy** button (`copyCodeBlock`) with fallback clipboard support and HTML sandbox preview.
   - Every AI message and drawer chat entry must show **time**, **model**, and **latency**.
   - Model rows must support **Test** (Success/Error + latency) and **Edit → Remove**.
   - Analytics must support `24 hours`, `7 days`, and `30 days` and update live on chat send or model test.
4. **Back Panel Sync:** Update `renderBackApiInspector()` and `btab-arch` so endpoints, payload JSON, and Kotlin filenames match `android/`.
5. **Verify Offline:** Open `docs/index.html` in a browser and confirm zero console errors across all screens.

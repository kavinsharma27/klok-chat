---
name: klok-provider-connector
description: Add or update BYOK AI provider presets, official web SVG icons, /v1 endpoint normalization, and model latency probes in KLOK CHAT API.
---

# Skill: KLOK CHAT Provider Connector

## When to Use
Use this skill when adding a new AI provider preset, updating base URLs, configuring official web SVG icons, or modifying `ModelProbeClient`.

## Checklist
1. **Preset Catalog (`domain/model/Models.kt`):**
   - Add a `ProviderPresetMeta` entry in `ProviderPresetCatalog.presets` with `id`, `name`, `type`, `baseUrl`, `defaultModelId`, `iconSlug`, `domain`, and `abbr`.
   - Add its ID to `ProviderPresetCatalog.addScreenOrder`.
   - Add at least one default `ModelSpec` in `ModelCatalog.defaults`.
2. **Official Web Icon (`ui/components/ProviderWebIcon.kt`):**
   - Confirm the `@lobehub/icons-static-svg` slug resolves and configure an appropriate light circular `bgTint` plus domain favicon fallback.
3. **Endpoint Validation (`Formatters.buildOpenAiEndpoint`):**
   - OpenAI-compatible custom URLs must end with `/v1` in `AddProviderScreen`.
   - Never duplicate `/v1/v1` when constructing `chat/completions` URLs.
4. **Latency Probe (`data/remote/ModelProbeClient.kt`):**
   - Measure elapsed time with `System.nanoTime()`, use minimal token limits (`max_tokens = 4`), and log outcomes to `LocalDatabase.logAnalyticsEvent`.
5. **Unit Test:** Update `ApiGuardsTest.kt` to assert the preset count and endpoint normalization.

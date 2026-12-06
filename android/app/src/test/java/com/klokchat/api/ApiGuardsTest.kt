package com.klokchat.api

import com.klokchat.api.core.export.ProjectZipExporter
import com.klokchat.api.core.security.TinkCryptoManager
import com.klokchat.api.data.local.LocalDatabase
import com.klokchat.api.domain.model.AnalyticsEvent
import com.klokchat.api.domain.model.AnalyticsRange
import com.klokchat.api.domain.model.Formatters
import com.klokchat.api.domain.model.ImageGenerationConfig
import com.klokchat.api.domain.model.ModelCatalog
import com.klokchat.api.domain.model.ModelTier
import com.klokchat.api.domain.model.ProviderPresetCatalog
import com.klokchat.api.domain.model.RequestOutcome
import com.klokchat.api.domain.model.RequestSource
import com.klokchat.api.domain.model.VideoGenerationConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiGuardsTest {

    @Test
    fun `maskApiKey hides inner secret characters`() {
        val masked = TinkCryptoManager.maskApiKey("AIzaSyDUMMY1234567890ABCD")
        assertEquals("AIza••••ABCD", masked)
        assertFalse(masked.contains("DUMMY"))
    }

    @Test
    fun `openAi endpoint normalizes v1 suffix without duplicating`() {
        assertEquals(
            "https://openrouter.ai/api/v1/chat/completions",
            Formatters.buildOpenAiEndpoint("https://openrouter.ai/api/v1", "chat/completions")
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            Formatters.buildOpenAiEndpoint("https://api.openai.com/", "chat/completions")
        )
    }

    @Test
    fun `provider catalog includes all 9 official presets`() {
        assertEquals(9, ProviderPresetCatalog.presets.size)
        val ids = ProviderPresetCatalog.presets.map { it.id }.toSet()
        assertTrue(setOf("google", "openai", "anthropic", "deepseek", "mistral", "nvidia", "openrouter", "qwen", "zai") == ids)
    }

    @Test
    fun `video config clamps duration to 10s when keyframes are enabled`() {
        val keyframeCfg = VideoGenerationConfig(
            durationSeconds = 15,
            startKeyframeUri = "content://start",
            endKeyframeUri = "content://end"
        ).validated()
        assertEquals(10, keyframeCfg.durationSeconds)

        val standardCfg = VideoGenerationConfig(durationSeconds = 15).validated()
        assertEquals(15, standardCfg.durationSeconds)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `image config rejects more than 14 reference images`() {
        ImageGenerationConfig(referenceImageUris = List(15) { "content://img/$it" })
    }

    @Test
    fun `model catalog excludes deep research and separates free vs paid`() {
        assertFalse(ModelCatalog.defaults.any { it.id.contains("deep-research", ignoreCase = true) })
        val freeIds = ModelCatalog.defaults.filter { it.tier == ModelTier.FREE }.map { it.id }
        assertTrue("gemini-4-hydrogen" in freeIds)
        assertFalse("gemini-nano-banana-2.1" in freeIds)
    }

    @Test
    fun `analytics excludes stopped requests from success rate`() {
        val now = System.currentTimeMillis()
        val events = listOf(
            AnalyticsEvent(source = RequestSource.CHAT, outcome = RequestOutcome.SUCCESS, latencyMs = 1000, inputTokens = 30, outputTokens = 120, timestampMillis = now - 1000),
            AnalyticsEvent(source = RequestSource.CHAT, outcome = RequestOutcome.FAILED, latencyMs = 500, timestampMillis = now - 500),
            AnalyticsEvent(source = RequestSource.CHAT, outcome = RequestOutcome.STOPPED, latencyMs = 200, timestampMillis = now - 100)
        )
        val snap = LocalDatabase.computeAnalyticsSnapshot(AnalyticsRange.DAYS_7, events, now)
        assertEquals(3, snap.totalRequests)
        assertEquals(50, snap.successRatePercent) // 1 of 2 non-stopped
        assertEquals(150, snap.reportedTokens)
        assertEquals(1, snap.reportedTokenRequests)
    }

    @Test
    fun `zip exporter detects multiple named fenced code blocks`() {
        val markdown = """
            ```html
            <!-- file: index.html -->
            <h1>Hello</h1>
            ```
            ```css
            // filename: styles.css
            body { color: white; }
            ```
        """.trimIndent()
        val blocks = ProjectZipExporter.extractCodeBlocks(markdown)
        assertEquals(2, blocks.size)
        assertEquals("index.html", blocks[0].fileName)
        assertEquals("styles.css", blocks[1].fileName)
    }
}

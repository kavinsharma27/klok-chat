package com.klokchat.api

import com.klokchat.api.data.remote.SseParsers
import com.klokchat.api.data.remote.mapHttpError
import com.klokchat.api.domain.model.AiError
import com.klokchat.api.domain.model.StreamChunk
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Streaming-protocol tests for the provider SSE parsers. These drive the parsers with
 * fixed event payloads so regressions in Gemini / OpenAI-compatible streaming are caught
 * without a live network call or API key.
 */
class StreamingClientTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun gemini(vararg events: String): List<StreamChunk> =
        events.flatMap { SseParsers.parseGeminiEvent(json, it) }

    private fun openAi(vararg events: String): List<StreamChunk> =
        events.flatMap { SseParsers.parseOpenAiEvent(json, it) }

    @Test
    fun `gemini stream separates thoughts from content`() {
        val chunks = gemini(
            """{"candidates":[{"content":{"parts":[{"text":"thinking...","thought":true}]}}]}""",
            """{"candidates":[{"content":{"parts":[{"text":"Hello"}]}}]}""",
            """{"candidates":[{"content":{"parts":[{"text":" world"}]},"finishReason":"STOP"}]}"""
        )
        val thinking = chunks.filterIsInstance<StreamChunk.ThinkingDelta>().joinToString("") { it.text }
        val content = chunks.filterIsInstance<StreamChunk.ContentDelta>().joinToString("") { it.text }
        assertEquals("thinking...", thinking)
        assertEquals("Hello world", content)
    }

    @Test
    fun `gemini usage report sums candidate and thought tokens`() {
        val chunks = gemini(
            """{"candidates":[],"usageMetadata":{"promptTokenCount":10,"candidatesTokenCount":40,"thoughtsTokenCount":5}}"""
        )
        val usage = chunks.filterIsInstance<StreamChunk.UsageReport>().single()
        assertEquals(10, usage.promptTokens)
        assertEquals(45, usage.outputTokens)
    }

    @Test
    fun `gemini grounding chunks become citations`() {
        val chunks = gemini(
            """{"candidates":[{"content":{"parts":[]},"groundingMetadata":{"groundingChunks":[{"web":{"uri":"https://a.example","title":"A"}}]}}]}"""
        )
        val citations = chunks.filterIsInstance<StreamChunk.Citations>().single()
        assertEquals("https://a.example", citations.sources.single().url)
    }

    @Test
    fun `gemini safety finish reason surfaces as safety block`() {
        val thrown = runCatching {
            gemini("""{"candidates":[{"content":{"parts":[{"text":"x"}]},"finishReason":"SAFETY"}]}""")
        }.exceptionOrNull()
        assertTrue(thrown is AiError.SafetyBlocked)
    }

    @Test
    fun `gemini malformed event is ignored rather than crashing the stream`() {
        assertTrue(gemini("not json at all").isEmpty())
    }

    @Test
    fun `openai stream parses reasoning and content deltas`() {
        val chunks = openAi(
            """{"choices":[{"delta":{"reasoning_content":"pondering"}}]}""",
            """{"choices":[{"delta":{"content":"Hi"}}]}""",
            """{"choices":[{"delta":{"content":" there"}}]}"""
        )
        assertEquals("pondering", chunks.filterIsInstance<StreamChunk.ThinkingDelta>().joinToString("") { it.text })
        assertEquals("Hi there", chunks.filterIsInstance<StreamChunk.ContentDelta>().joinToString("") { it.text })
    }

    @Test
    fun `openai done marker finishes the stream`() {
        val chunks = openAi("[DONE]")
        assertEquals("STOP", (chunks.single() as StreamChunk.Finished).reason)
    }

    @Test
    fun `openai usage is reported when present`() {
        val chunks = openAi("""{"choices":[{"delta":{}}],"usage":{"prompt_tokens":7,"completion_tokens":13}}""")
        val usage = chunks.filterIsInstance<StreamChunk.UsageReport>().single()
        assertEquals(7, usage.promptTokens)
        assertEquals(13, usage.outputTokens)
    }

    @Test
    fun `sse data lines ignore comments and keepalives`() {
        assertNull(SseParsers.sseData(": keep-alive"))
        assertNull(SseParsers.sseData("data:"))
        assertEquals("""{"a":1}""", SseParsers.sseData("data: {\"a\":1}"))
    }

    @Test
    fun `http error mapping distinguishes auth quota and billing`() {
        assertTrue(mapHttpError(401, "bad key") is AiError.InvalidKey)
        assertTrue(mapHttpError(429, "slow down") is AiError.QuotaExceeded)
        assertTrue(mapHttpError(403, "billing not enabled") is AiError.BillingRequired)
        assertTrue(mapHttpError(402, "") is AiError.BillingRequired)
    }
}

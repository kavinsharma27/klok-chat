package com.klokchat.api.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/**
 * Bidirectional WebSocket session client for gemini-4-live and gemini-4-live-translate
 * with session resumption token handling and PCM audio frame decoding.
 */
class LiveWebSocketClient(
    private val httpClient: OkHttpClient,
    private val json: Json
) {
    private var webSocket: WebSocket? = null
    private var resumptionHandle: String? = null

    fun connect(
        apiKey: String,
        translateMode: Boolean,
        sourceLang: String,
        targetLang: String,
        onStatus: (String) -> Unit,
        onAudioBase64: (String) -> Unit,
        onTextDelta: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val model = if (translateMode) "gemini-4-live-translate" else "gemini-4-live"
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                onStatus("Connected ($model)")
                val setup = buildSetupPayload(model, translateMode, sourceLang, targetLang, resumptionHandle)
                ws.send(setup.toString())
            }

            override fun onMessage(ws: WebSocket, text: String) {
                val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                root["sessionResumptionUpdate"]?.jsonObject?.get("newHandle")
                    ?.jsonPrimitive?.contentOrNull?.let { resumptionHandle = it }

                val parts = root["serverContent"]?.jsonObject?.get("modelTurn")
                    ?.jsonObject?.get("parts")?.jsonArray ?: return

                parts.forEach { elem ->
                    val obj = elem.jsonObject
                    obj["text"]?.jsonPrimitive?.contentOrNull?.let(onTextDelta)
                    val inline = obj["inlineData"]?.jsonObject
                    val mime = inline?.get("mimeType")?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (mime.startsWith("audio/")) {
                        inline?.get("data")?.jsonPrimitive?.contentOrNull?.let(onAudioBase64)
                    }
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                onError(t.message ?: "Live WebSocket disconnected")
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                onStatus("Session ended")
            }
        })
    }

    fun sendAudioChunkBase64(pcmBase64: String) {
        val payload = buildJsonObject {
            putJsonObject("realtimeInput") {
                putJsonArray("mediaChunks") {
                    add(
                        buildJsonObject {
                            put("mimeType", "audio/pcm;rate=16000")
                            put("data", pcmBase64)
                        }
                    )
                }
            }
        }
        webSocket?.send(payload.toString())
    }

    fun disconnect() {
        webSocket?.close(1000, "User ended live session")
        webSocket = null
    }

    private fun buildSetupPayload(
        model: String,
        translateMode: Boolean,
        sourceLang: String,
        targetLang: String,
        handle: String?
    ) = buildJsonObject {
        putJsonObject("setup") {
            put("model", "models/$model")
            if (translateMode) {
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        add(
                            buildJsonObject {
                                put("text", "Translate spoken speech live from $sourceLang to $targetLang naturally and concisely.")
                            }
                        )
                    }
                }
            }
            if (!handle.isNullOrBlank()) {
                putJsonObject("sessionResumption") { put("handle", handle) }
            }
        }
    }
}

package com.klokchat.api.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.klokchat.api.domain.model.AnalyticsEvent
import com.klokchat.api.domain.model.AnalyticsRange
import com.klokchat.api.domain.model.AnalyticsSnapshot
import com.klokchat.api.domain.model.AppMode
import com.klokchat.api.domain.model.ChatMessage
import com.klokchat.api.domain.model.ChatSession
import com.klokchat.api.domain.model.MessageRole
import com.klokchat.api.domain.model.ModelCatalog
import com.klokchat.api.domain.model.ModelSpec
import com.klokchat.api.domain.model.ModelTier
import com.klokchat.api.domain.model.Persona
import com.klokchat.api.domain.model.ProviderPresetCatalog
import com.klokchat.api.domain.model.ProviderProfile
import com.klokchat.api.domain.model.ProviderType
import com.klokchat.api.domain.model.RequestOutcome
import com.klokchat.api.domain.model.RequestSource
import com.klokchat.api.domain.model.ThinkingLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Local SQLite store with portable offline full-text search, editable model catalog,
 * 9 seeded provider presets, per-message latency metadata, and privacy-preserving
 * on-device request analytics (up to 30 days or 10,000 requests; zero prompts/replies/keys).
 */
class LocalDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE sessions (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                last_model_id TEXT NOT NULL DEFAULT '',
                last_latency_ms INTEGER,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE messages (
                id TEXT PRIMARY KEY,
                session_id TEXT NOT NULL,
                role TEXT NOT NULL,
                body TEXT NOT NULL,
                thinking TEXT NOT NULL,
                image_path TEXT,
                video_url TEXT,
                video_job_id TEXT,
                video_status TEXT,
                model_id TEXT NOT NULL,
                latency_ms INTEGER,
                is_error INTEGER NOT NULL DEFAULT 0,
                finish_reason TEXT,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        // Portable full-text index. Android's bundled SQLite does not always ship the
        // optional FTS5 module, so we keep an ordinary table and query it with LIKE.
        db.execSQL(
            """
            CREATE TABLE messages_search (
                message_id TEXT PRIMARY KEY,
                session_id TEXT NOT NULL,
                body TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_messages_search_session ON messages_search(session_id)")
        db.execSQL(
            """
            CREATE TABLE provider_profiles (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                base_url TEXT NOT NULL,
                custom_model_id TEXT NOT NULL,
                has_paid_billing INTEGER NOT NULL,
                is_active INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE models (
                id TEXT PRIMARY KEY,
                display_name TEXT NOT NULL,
                provider_id TEXT NOT NULL,
                provider_type TEXT NOT NULL,
                tier TEXT NOT NULL,
                modes_csv TEXT NOT NULL,
                default_thinking TEXT NOT NULL,
                notes TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE personas (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                system_prompt TEXT NOT NULL,
                icon_label TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE request_analytics (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source TEXT NOT NULL,
                outcome TEXT NOT NULL,
                retries INTEGER NOT NULL,
                latency_ms INTEGER NOT NULL,
                input_tokens INTEGER,
                output_tokens INTEGER,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        seedDefaults(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS sessions")
        db.execSQL("DROP TABLE IF EXISTS messages")
        db.execSQL("DROP TABLE IF EXISTS messages_search")
        db.execSQL("DROP TABLE IF EXISTS provider_profiles")
        db.execSQL("DROP TABLE IF EXISTS models")
        db.execSQL("DROP TABLE IF EXISTS personas")
        db.execSQL("DROP TABLE IF EXISTS request_analytics")
        onCreate(db)
    }

    private fun seedDefaults(db: SQLiteDatabase) {
        ProviderPresetCatalog.presets.forEach { preset ->
            val cv = ContentValues().apply {
                put("id", preset.id)
                put("name", preset.name)
                put("type", preset.type.name)
                put("base_url", preset.baseUrl)
                put("custom_model_id", preset.defaultModelId)
                put("has_paid_billing", 0)
                put("is_active", if (preset.id == DEFAULT_GEMINI_PROFILE_ID) 1 else 0)
            }
            db.insert("provider_profiles", null, cv)
        }

        seedDefaultModels(db)

        val defaultPersonas = listOf(
            Persona("persona_general", "General Assistant", "You are a clear, concise, technically accurate AI assistant.", "AI"),
            Persona("persona_kotlin", "Kotlin Architect", "You are a senior Android Kotlin and Jetpack Compose engineer. Provide production-ready code with clear architecture.", "KT"),
            Persona("persona_sql", "SQL & DB Debugger", "You are an expert in MySQL, Oracle PL/SQL, SQLite FTS5, and MongoDB query optimization.", "DB"),
            Persona("persona_creative", "Media Prompt Designer", "Craft vivid, high-resolution 4K HDR visual and video prompts with crisp typography and composition details.", "4K")
        )
        defaultPersonas.forEach { p ->
            val cv = ContentValues().apply {
                put("id", p.id)
                put("title", p.title)
                put("system_prompt", p.systemPrompt)
                put("icon_label", p.iconLabel)
            }
            db.insert("personas", null, cv)
        }
    }

    private fun seedDefaultModels(db: SQLiteDatabase) {
        ModelCatalog.defaults.forEach { m ->
            val cv = ContentValues().apply {
                put("id", m.id)
                put("display_name", m.displayName)
                put("provider_id", m.providerId)
                put("provider_type", m.providerType.name)
                put("tier", m.tier.name)
                put("modes_csv", m.supportedModes.joinToString(",") { it.name })
                put("default_thinking", m.defaultThinking.name)
                put("notes", m.notes)
            }
            db.insertWithOnConflict("models", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    // ---- SESSIONS & MESSAGES ----

    suspend fun upsertSession(session: ChatSession) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("id", session.id)
            put("title", session.title)
            put("last_model_id", session.lastModelId)
            if (session.lastLatencyMs != null) put("last_latency_ms", session.lastLatencyMs) else putNull("last_latency_ms")
            put("updated_at", session.updatedAtMillis)
        }
        writableDatabase.insertWithOnConflict("sessions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun getSessions(): List<ChatSession> = withContext(Dispatchers.IO) {
        val out = mutableListOf<ChatSession>()
        readableDatabase.rawQuery(
            "SELECT id, title, last_model_id, last_latency_ms, updated_at FROM sessions ORDER BY updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out += ChatSession(
                    id = c.getString(0),
                    title = c.getString(1),
                    lastModelId = c.getString(2),
                    lastLatencyMs = if (c.isNull(3)) null else c.getLong(3),
                    updatedAtMillis = c.getLong(4)
                )
            }
        }
        out
    }

    suspend fun saveMessage(msg: ChatMessage) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", msg.id)
            put("session_id", msg.sessionId)
            put("role", msg.role.name)
            put("body", msg.text)
            put("thinking", msg.thinkingText)
            put("image_path", msg.imageLocalPath)
            put("video_url", msg.videoUrl)
            put("video_job_id", msg.videoJobId)
            put("video_status", msg.videoStatusLabel)
            put("model_id", msg.modelId)
            if (msg.latencyMs != null) put("latency_ms", msg.latencyMs) else putNull("latency_ms")
            put("is_error", if (msg.isError) 1 else 0)
            put("finish_reason", msg.finishReason)
            put("timestamp", msg.timestampMillis)
        }
        db.insertWithOnConflict("messages", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        db.delete("messages_search", "message_id = ?", arrayOf(msg.id))
        val searchRow = ContentValues().apply {
            put("message_id", msg.id)
            put("session_id", msg.sessionId)
            put("body", msg.text)
        }
        db.insert("messages_search", null, searchRow)
    }

    suspend fun getMessages(sessionId: String): List<ChatMessage> = withContext(Dispatchers.IO) {
        val out = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            """
            SELECT id, session_id, role, body, thinking, image_path, video_url, video_job_id,
                   video_status, model_id, latency_ms, is_error, finish_reason, timestamp
            FROM messages WHERE session_id = ? ORDER BY timestamp ASC
            """.trimIndent(),
            arrayOf(sessionId)
        ).use { c ->
            while (c.moveToNext()) {
                out += ChatMessage(
                    id = c.getString(0),
                    sessionId = c.getString(1),
                    role = MessageRole.valueOf(c.getString(2)),
                    text = c.getString(3),
                    thinkingText = c.getString(4),
                    imageLocalPath = c.getString(5),
                    videoUrl = c.getString(6),
                    videoJobId = c.getString(7),
                    videoStatusLabel = c.getString(8),
                    modelId = c.getString(9),
                    latencyMs = if (c.isNull(10)) null else c.getLong(10),
                    isError = c.getInt(11) == 1,
                    finishReason = c.getString(12),
                    timestampMillis = c.getLong(13)
                )
            }
        }
        out
    }

    suspend fun searchOffline(query: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val sanitized = query.trim().replace("%", "").replace("_", "")
        if (sanitized.isBlank()) return@withContext emptyList()
        val out = mutableListOf<Pair<String, String>>()
        runCatching {
            readableDatabase.rawQuery(
                """
                SELECT session_id, substr(body, 1, 120) FROM messages_search
                WHERE body LIKE ? GROUP BY session_id ORDER BY session_id LIMIT 25
                """.trimIndent(),
                arrayOf("%$sanitized%")
            ).use { c ->
                while (c.moveToNext()) {
                    out += c.getString(0) to c.getString(1)
                }
            }
        }
        out
    }

    // ---- PROVIDERS ----

    suspend fun getProfiles(): List<ProviderProfile> = withContext(Dispatchers.IO) {
        val out = mutableListOf<ProviderProfile>()
        readableDatabase.rawQuery(
            "SELECT id, name, type, base_url, custom_model_id, has_paid_billing, is_active FROM provider_profiles",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out += ProviderProfile(
                    id = c.getString(0),
                    name = c.getString(1),
                    type = ProviderType.valueOf(c.getString(2)),
                    baseUrl = c.getString(3),
                    customModelId = c.getString(4),
                    hasPaidBilling = c.getInt(5) == 1,
                    isActive = c.getInt(6) == 1
                )
            }
        }
        out
    }

    suspend fun upsertProfile(profile: ProviderProfile) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        if (profile.isActive) {
            db.execSQL("UPDATE provider_profiles SET is_active = 0")
        }
        val cv = ContentValues().apply {
            put("id", profile.id)
            put("name", profile.name)
            put("type", profile.type.name)
            put("base_url", profile.baseUrl)
            put("custom_model_id", profile.customModelId)
            put("has_paid_billing", if (profile.hasPaidBilling) 1 else 0)
            put("is_active", if (profile.isActive) 1 else 0)
        }
        db.insertWithOnConflict("provider_profiles", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun setActiveProfile(profileId: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.execSQL("UPDATE provider_profiles SET is_active = 0")
        db.execSQL("UPDATE provider_profiles SET is_active = 1 WHERE id = ?", arrayOf(profileId))
    }

    // ---- MODELS (EDITABLE CATALOG) ----

    suspend fun getModels(): List<ModelSpec> = withContext(Dispatchers.IO) {
        val out = mutableListOf<ModelSpec>()
        readableDatabase.rawQuery(
            "SELECT id, display_name, provider_id, provider_type, tier, modes_csv, default_thinking, notes FROM models",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val modes = c.getString(5).split(",").mapNotNull { token ->
                    runCatching { AppMode.valueOf(token.trim()) }.getOrNull()
                }.toSet().ifEmpty { setOf(AppMode.CHAT) }
                out += ModelSpec(
                    id = c.getString(0),
                    displayName = c.getString(1),
                    providerId = c.getString(2),
                    providerType = ProviderType.valueOf(c.getString(3)),
                    tier = ModelTier.valueOf(c.getString(4)),
                    supportedModes = modes,
                    defaultThinking = runCatching { ThinkingLevel.valueOf(c.getString(6)) }.getOrDefault(ThinkingLevel.LOW),
                    notes = c.getString(7)
                )
            }
        }
        out
    }

    suspend fun upsertModel(model: ModelSpec) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("id", model.id)
            put("display_name", model.displayName)
            put("provider_id", model.providerId)
            put("provider_type", model.providerType.name)
            put("tier", model.tier.name)
            put("modes_csv", model.supportedModes.joinToString(",") { it.name })
            put("default_thinking", model.defaultThinking.name)
            put("notes", model.notes)
        }
        writableDatabase.insertWithOnConflict("models", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun deleteModel(modelId: String) = withContext(Dispatchers.IO) {
        writableDatabase.delete("models", "id = ?", arrayOf(modelId))
    }

    suspend fun restoreDefaultModels() = withContext(Dispatchers.IO) {
        seedDefaultModels(writableDatabase)
    }

    // ---- PERSONAS ----

    suspend fun getPersonas(): List<Persona> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Persona>()
        readableDatabase.rawQuery("SELECT id, title, system_prompt, icon_label FROM personas", null).use { c ->
            while (c.moveToNext()) {
                out += Persona(c.getString(0), c.getString(1), c.getString(2), c.getString(3))
            }
        }
        out
    }

    suspend fun upsertPersona(persona: Persona) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("id", persona.id)
            put("title", persona.title)
            put("system_prompt", persona.systemPrompt)
            put("icon_label", persona.iconLabel)
        }
        writableDatabase.insertWithOnConflict("personas", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ---- ON-DEVICE REQUEST ANALYTICS (UP TO 30 DAYS OR 10,000 REQUESTS) ----

    suspend fun logAnalyticsEvent(event: AnalyticsEvent) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("source", event.source.name)
            put("outcome", event.outcome.name)
            put("retries", event.retries)
            put("latency_ms", event.latencyMs)
            if (event.inputTokens != null) put("input_tokens", event.inputTokens) else putNull("input_tokens")
            if (event.outputTokens != null) put("output_tokens", event.outputTokens) else putNull("output_tokens")
            put("timestamp", event.timestampMillis)
        }
        db.insert("request_analytics", null, cv)

        // Enforce retention: max 30 days and max 10,000 rows
        val cutoff = System.currentTimeMillis() - AnalyticsRange.DAYS_30.durationMillis
        db.delete("request_analytics", "timestamp < ?", arrayOf(cutoff.toString()))
        db.execSQL(
            """
            DELETE FROM request_analytics WHERE id NOT IN (
                SELECT id FROM request_analytics ORDER BY timestamp DESC LIMIT 10000
            )
            """.trimIndent()
        )
    }

    suspend fun getAnalyticsSnapshot(range: AnalyticsRange, nowMillis: Long = System.currentTimeMillis()): AnalyticsSnapshot =
        withContext(Dispatchers.IO) {
            val startMillis = nowMillis - range.durationMillis
            val events = mutableListOf<AnalyticsEvent>()
            readableDatabase.rawQuery(
                """
                SELECT id, source, outcome, retries, latency_ms, input_tokens, output_tokens, timestamp
                FROM request_analytics WHERE timestamp >= ? ORDER BY timestamp ASC
                """.trimIndent(),
                arrayOf(startMillis.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    events += AnalyticsEvent(
                        id = c.getLong(0),
                        source = runCatching { RequestSource.valueOf(c.getString(1)) }.getOrDefault(RequestSource.CHAT),
                        outcome = runCatching { RequestOutcome.valueOf(c.getString(2)) }.getOrDefault(RequestOutcome.FAILED),
                        retries = c.getInt(3),
                        latencyMs = c.getLong(4),
                        inputTokens = if (c.isNull(5)) null else c.getInt(5),
                        outputTokens = if (c.isNull(6)) null else c.getInt(6),
                        timestampMillis = c.getLong(7)
                    )
                }
            }
            computeAnalyticsSnapshot(range, events, nowMillis)
        }

    // ---- FULL DEVICE DATA WIPE ----

    suspend fun wipeAllUserData() = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("sessions", null, null)
            db.delete("messages", null, null)
            db.delete("messages_search", null, null)
            db.delete("request_analytics", null, null)
            db.delete("provider_profiles", null, null)
            db.delete("models", null, null)
            db.delete("personas", null, null)
            seedDefaults(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        private const val DB_NAME = "klokchat_local.db"
        private const val DB_VERSION = 3
        const val DEFAULT_GEMINI_PROFILE_ID = "google"

        fun computeAnalyticsSnapshot(
            range: AnalyticsRange,
            events: List<AnalyticsEvent>,
            nowMillis: Long = System.currentTimeMillis()
        ): AnalyticsSnapshot {
            val total = events.size
            val chatCount = events.count { it.source == RequestSource.CHAT }
            val lanCount = events.count { it.source == RequestSource.LAN_SERVER }
            val failedCount = events.count { it.outcome == RequestOutcome.FAILED }
            val stoppedCount = events.count { it.outcome == RequestOutcome.STOPPED }
            val successCount = events.count { it.outcome == RequestOutcome.SUCCESS }
            val retriesCount = events.sumOf { it.retries }

            val nonStopped = (total - stoppedCount).coerceAtLeast(0)
            val successRate = if (nonStopped > 0) ((successCount * 100.0) / nonStopped).roundToInt() else 0

            val completedEvents = events.filter { it.outcome != RequestOutcome.STOPPED }
            val avgRespSec = if (completedEvents.isNotEmpty()) {
                completedEvents.map { it.latencyMs }.average() / 1000.0
            } else {
                0.0
            }

            val reportedEvents = events.filter { it.inputTokens != null || it.outputTokens != null }
            val inputTokens = reportedEvents.sumOf { it.inputTokens ?: 0 }
            val outputTokens = reportedEvents.sumOf { it.outputTokens ?: 0 }

            val startMillis = nowMillis - range.durationMillis
            val bucketSize = (range.durationMillis / 7L).coerceAtLeast(1L)
            val buckets = IntArray(7)
            events.forEach { ev ->
                val idx = (((ev.timestampMillis - startMillis).coerceAtLeast(0L)) / bucketSize).toInt().coerceIn(0, 6)
                buckets[idx]++
            }

            val startLabel = when (range) {
                AnalyticsRange.HOURS_24 -> "24h ago"
                else -> SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(startMillis))
            }

            return AnalyticsSnapshot(
                range = range,
                totalRequests = total,
                successRatePercent = successRate,
                avgResponseSeconds = avgRespSec,
                reportedTokens = inputTokens + outputTokens,
                chatCount = chatCount,
                lanServerCount = lanCount,
                failedCount = failedCount,
                stoppedCount = stoppedCount,
                retriesCount = retriesCount,
                inputTokens = inputTokens,
                outputTokens = outputTokens,
                reportedTokenRequests = reportedEvents.size,
                activityBuckets = buckets.toList(),
                startDateLabel = startLabel
            )
        }
    }
}
